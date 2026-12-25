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
- **Part 2, "Part 2: the screens" below** (written 2026-12-25, after the overhaul merged): the search bar,
  expanded search, in-chat search, the Starred screens, the overflow menus, the view models over part 1's state, the
  navigation, the screenshots and the hands-on runs. It goes back to the owner for agreement before it is built.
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
4. **Part 2:** "Part 2: the screens", once agreed, on `feature/search-screens` (its own "Order of work").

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

Part 1's share of the criteria. The rest, and the screens' part of these, are in "Proof, part 2". Unit tests are under each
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

### Part 2: the screens

**Status of part 2:** Draft. **EGM review of part 2:** not yet run (question P2-4). **Branch:** `feature/search-screens`
from `main`, after part 1's three branches and items 15 and 17 (both parts) have merged.

Checked against `main` at `24a1b72`, with the overhaul merged (PR 130) and item 11 built (PR 133, PR 138). Items 15
and 17 and this plan's part 1 are not built yet; part 2 uses their types as their agreed plans name them, and item
17's part 2 as drafted in PR 144 (not agreed yet). Folders:

| Short | Folder |
|---|---|
| `chats/` | `android/feature/chats/src/main/kotlin/com/xenostar/zapfast/feature/chats/` |
| `conv/` | `android/feature/conversation/src/main/kotlin/com/xenostar/zapfast/feature/conversation/` |
| `ds/` | `android/core/designsystem/src/main/kotlin/com/xenostar/zapfast/core/designsystem/` |
| `shell/` | `android/app/src/main/kotlin/com/xenostar/zapfast/shell/` |
| `data/`, `model/`, `testing/` | as in part 1 |

Tests are in the same module's `src/test/kotlin/`, same package path; screenshots in its `src/test/snapshots/`.

**Words of this part:** *the search screen* is expanded search, drawn as its own shell entry (question P2-1). *The
field* is a search text field; *the pause* is the 300 ms wait after the last key before a search is sent. *A
target* is the message a chat opens at. *The global Starred screen* is the one from Chats; *a chat's Starred
screen* is the one from a conversation.

#### What is there today

- `ChatsScreen` draws `ZapLargeTitleBar(title, state, subtitle)` (`ds/component/ZapLargeTitleBar.kt`), pull to
  reconnect and a `LazyColumn` of `ChatRow`s. The title bar has no slot for actions or for anything under the title,
  and Chats has no overflow menu. Item 17's part 2 adds the filter row under the title bar and `ArchivedKey` with
  `ZapSubScreenBar` (`ds/component/ZapSubScreenBar.kt`, back, title, optional actions).
- The conversation's `TopBar` (`conv/TopBar.kt`) is back, avatar, name and status line in a `surfaceContainer` with a
  bottom radius of 28, over the `PinnedBanner`; there is no overflow menu. `ConversationScreen` cross-fades
  `SelectionBar` and `TopBar`, hides the composer while selecting, and places `ZapSelectionToolbar` with
  `toolbarRoom`, padding the snackbar host by the same.
- Item 11 built opening at a message on screen for quote taps: `conv/Jumping.kt` (the "Loading…" row `JumpLoading`,
  `LazyListState.centre(index, smooth)`), `LaunchedEffect(state.jump)` in `ConversationScreen` (centre, then
  `pointedOut` for `HIGHLIGHT_MS` = 1500 in `ds/component/MessageBubble.kt`), and the snackbars for `Missing` and
  `Failed`. `ConversationViewModel` is `@AssistedInject` with `Factory.create(chatId)`, and its `init` calls
  `repository.open(chat)`.
- `ZapSelectionToolbar(items)` (`ds/expressive/SelectionToolbar.kt`) is icons only; `ToolbarItem` has `icon`, `label`,
  `filled`, `dimmed`, `iconFilled`, `onClick`, and a dimmed item still takes taps.
- `ConvBubble(…, inert = true)` (`conv/BubbleContent.kt`) draws a bubble that takes no tap, as message info's preview
  does; `MessageInfoViewModel.bubble(message, names)` builds the one `ConvItem.Bubble` with `items(…)`. A starred
  message already shows the star in its meta row (item 11).
- `MarkupBody` (private in `conv/BubbleContent.kt`) draws `markupText(spans, accent, quoteBar)` from
  `ds/component/MarkupText.kt`. `parseMarkup`'s spans keep no offsets into the source text.
- `MessageMenu` (`ds/component/MessageMenu.kt`) is a plain M3 `DropdownMenu`; no expressive menu exists yet (DESIGN
  §15 row 29). `ZapWavyProgress(null)`, `EmptyState`, `BlurredPreview`, `ShapeAvatar` and `ZapTonalIconButton`
  exist. The icons Search, MoreVert, CalendarMonth, KeyboardArrowUp, KeyboardArrowDown, Close, Image, Link,
  Description, Check, Star and ArrowBack are vendored; no icon is added.
- `MainShellViewModel.open(chat)` pops every entry that is not a conversation or a top-level key and keeps one
  conversation; `openViewer`, `openForward` and `openInfo` compare `ConversationKey(chatId)` for equality.

#### Files that change, part 2

| File | Change |
|---|---|
| `ds/component/ZapLargeTitleBar.kt` | edited: `actions: @Composable RowScope.() -> Unit = {}` (trailing 56 dp `ZapTonalIconButton`s, DESIGN "Large screen title") and `below: @Composable () -> Unit = {}`, drawn under the title in the expanded part (the search bar) |
| `ds/expressive/ZapSearchBar.kt` | new: the collapsed M3E `SearchBar` with `SearchBarDefaults.InputField`, read-only, a leading search icon and the placeholder; a tap calls `onOpen`. `ZapSearchField`: the field the search screen and in-chat search type into (`surfaceContainerHighest`, 48 dp, back, clear while it has text, up to 200 characters, IME action Search) |
| `ds/expressive/ZapMenu.kt` | new, unless item 17 has built one: M3E's expressive `DropdownMenu` with `DropdownMenuItem`s (DESIGN §15 row 29), `ZapMenu(expanded, onDismiss, items: List<MenuItem>)` with `MenuItem` as `MessageMenu` has it; item 17's selection overflow and this part's three overflows use it |
| `ds/expressive/ZapDatePicker.kt` | new: M3 `DatePickerDialog` with `DatePicker`, `selectableDates` up to today in the phone's zone, "Cancel" and "OK" |
| `ds/expressive/SelectionToolbar.kt` | edited: `label: String? = null` drawn between the buttons (`labelLarge`, a polite live region), and `ToolbarItem.enabled = true` (a disabled item is drawn at 38 % and takes no tap, unlike `dimmed`) |
| `ds/component/MarkupText.kt` | edited: `markupText(…, marks: List<IntRange> = emptyList(), current: IntRange? = null)` adds `SpanStyle(background = tertiaryContainer, color = onTertiaryContainer)` over `marks`, offsets into the drawn text |
| `ds/component/MatchRing.kt` | new: `Modifier.matchRing(layout: TextLayoutResult?, range: IntRange?)`: draws `getPathForRange(range)` filled `tertiary` behind the text with a 2 dp `tertiary` ring 2 dp outside it, and the text's colour over it `onTertiary` through the span; nothing when `range` is null |
| `ds/component/MediaGrid.kt` | new: `MediaGrid(tiles: List<MediaTile>, onTap)`: 3 columns, gap 4, tiles radius 6, the outer corners of the grid 20 (DESIGN MediaDocs), `BlurredPreview` for each, a duration badge for a video, a star for a starred tile; the later media screen (item 21) reuses it |
| `chats/ChatsScreen.kt` | edited: the title bar gains the overflow (Starred messages) and, in `below`, `ZapSearchBar`; `ChatsRoute` gains `onOpenSearch` and `onOpenStarred` |
| `chats/archived/ArchivedScreen.kt` (item 17's) | edited: a search action in `ZapSubScreenBar` calling `onOpenSearch` |
| `chats/search/SearchViewModel.kt` | new: "The search screen's view model" |
| `chats/search/SearchScreen.kt` | new: "The search screen" |
| `chats/search/SearchRows.kt` | new: `ContactRowView`, `HitRowView`, `SnippetText`, `SectionHeader`; chat rows are `ChatRow` with a bold range and the "Archived" label |
| `chats/ChatRow.kt` | edited: `nameMatch: IntRange? = null` (bold `primary`) and `archivedLabel: Boolean = false` |
| `chats/RowDescription.kt` | edited: "Archived" in the spoken row |
| `android/feature/chats/src/main/res/values/strings.xml` | edited: the search screen's words ("Strings") |
| `shell/MainShell.kt` | edited: "The shell" |
| `conv/ConversationViewModel.kt` | edited: `Factory.create(chatId, at: MessageRef?)`; the overflow, in-chat search and opening at a target ("In-chat search", "Opening at a target") |
| `conv/ConversationUiState.kt` | edited: `search: InChatSearchUi?` and `overflow: Boolean` |
| `conv/TopBar.kt` | edited: a trailing overflow button (`MoreVert`, spoken "More options") opening `ZapMenu` with Search and Starred messages |
| `conv/ChatSearchBar.kt` | new: the top bar while searching: `ZapSearchField`, the date button, the day chip |
| `conv/ConversationScreen.kt` | edited: the search bar in place of `TopBar`, the toolbar in place of the composer, the highlights passed to the bubbles, the starred jump |
| `conv/BubbleContent.kt` | edited: `ConvBubble` and `MarkupBody` take `marks` and `current` (from `InChatSearchUi`); `ringWhole: Boolean` rings the bubble |
| `conv/Items.kt` | edited: `singleBubble(message, names, zone)`, moved from `MessageInfoViewModel.bubble`, which now calls it |
| `conv/starred/StarredViewModel.kt` | new: "The Starred screens' view model" |
| `conv/starred/StarredScreen.kt` | new: "The Starred screens" |
| `android/feature/conversation/src/main/res/values/strings.xml` | edited: the in-chat search and Starred words |
| `android/feature/chats/build.gradle.kts`, `android/feature/conversation/build.gradle.kts` | unchanged: both already depend on `core:data` and `core:designsystem` |
| tests | see "Proof, part 2" |
| `docs/design/DESIGN.md` | edited when built: §8's Search row names `ZapSearchBar` and the search screen; the screen table's ChatsSearch row reads `SearchKey`; §15 rows 13, 23 and 29 record what this item chose |
| `docs/system-review/02-chat-list-and-organization.md`, `03-conversation-and-messaging.md` | edited when built: the screens |
| `docs/changes/033-search-and-starred/build.md` | edited when built: the hands-on runs, the log check and the speed measure |

#### The shell (`MainShell.kt`)

- `data object SearchKey : ShellKey`, entering with the shared fade of DESIGN §5 (no side slide: it grows out of the
  bar). `openSearch()` pushes it over the top (Chats or Archived); a second `openSearch()` with it on top does
  nothing.
- `data class StarredKey(val chat: String?) : ShellKey`, entering from the side. `openStarred(chat: ChatId?)` pushes
  it: over Chats with `null`, over the chat's conversation with its id.
- `ConversationKey(chatId: String, at: MessageRef? = null)`. `open(chat, at = null)` pops down to the nearest
  `ConversationKey`, `TopLevelKey`, `ArchivedKey` (item 17), `SearchKey` or `StarredKey(null)`, so Back from a chat
  opened from the search screen or the global Starred screen returns to it (spec question 4). If the top is then
  already that chat's conversation, the target goes to it as a jump (`pendingJump`, below) and nothing is pushed;
  otherwise the new key replaces a conversation on top, as today.
- `pendingJump: StateFlow<Pair<ChatId, MessageRef>?>` and `takeJump(chat)`: the conversation's route collects it and
  calls its view model's `jumpTo`, so a chat that is already open moves to the target without being rebuilt.
- `openViewer`, `openForward` and `openInfo` compare `(top as? ConversationKey)?.chatId` instead of a whole key, so
  a conversation opened at a target still takes them.
- From a chat's Starred screen, a tap pops `StarredKey(chat)` and hands the target to the conversation under it with
  `pendingJump` (question P2-3).
- The nav bar shows only when the top is a `TopLevelKey`, as today, so it is hidden on the search and Starred
  screens.
- The class doc's stack rule is rewritten: Chats, then optionally Archived, then optionally the search screen or the
  global Starred screen, then one conversation and what sits over it.

#### The Chats top bar (`ChatsScreen.kt`)

- Order, top to bottom: `ZapLargeTitleBar` ("Chats", the status subtitle, the overflow action) with `ZapSearchBar`
  in `below`; item 17's filter row; the list.
- **The overflow:** one 56 dp tonal `MoreVert` button, spoken "More options", opening `ZapMenu` with "Starred
  messages" (`onOpenStarred`). Later items add rows (spec "Shared pieces").
- **The search bar:** the placeholder "Search chats and messages", no avatar chip (spec question 1). Its height
  joins the title bar's expanded height. It leaves with the title as the list scrolls up and comes back as the list
  scrolls down by any amount, while the title only returns at the top (question P2-2). Under reduced motion it moves
  with the list and does not animate.
- A tap calls `onOpenSearch`; the bar is the shared element (`sharedBounds` with key `"search"`, through
  `LocalZapSharedTransition`) of the search screen's header, so the bar grows into it.
- **Why not M3E `AppBarWithSearch`** (spec "Alternatives", DESIGN §15 row 23): it replaces the title bar, so the
  large "Chats" title and its status subtitle from step 3b would go. It stays a candidate for item 21.

#### The search screen's view model (`chats/search/SearchViewModel.kt`)

`@HiltViewModel`, over `SearchRepository`, `ChatRepository`, `CoreBridge` (its `contacts`, and item 15's `known`
and `EnsureChat`) and `Names`, scoped to the `SearchKey` entry.

- State in `SavedStateHandle`: `query` (up to 200 characters) and `scope`. Rotation and the keyboard keep both and
  the results (spec "Rotation"); after the process is killed the shell starts on Chats, so nothing is restored
  (spec).
- **Sending:** `query` and `scope` are combined, trimmed, `distinctUntilChanged`, then `debounce(300)` (the pause),
  except that a scope change sends at once. What is sent: nothing for a blank query under All; `search("", scope)`
  for a query of fewer than two characters under a scope (owner, plan EGM question 2); `search(query, scope)` for
  two characters or more. One character under All sends nothing and lists only chats and contacts (AC-4).
- **State:** `SearchUi(query, scope, results: SearchResults?, searching: Boolean, hint: Boolean)`, where
  `results` is part 1's `results(…)` and `searching` is true while a sent request has no answer (the progress bar).
  `results` is recomputed only when the query, the scope or the answer changes, and the last one is kept otherwise
  (spec "Results do not move while open"): the chats and contacts are read with `first()` at those moments, not
  combined.
- `retry()` sends the newest request again. `clearQuery()` empties the field and keeps the scope.
- `openContact(contact)` sends item 15's `FfiCommand.EnsureChat(contact.id, contact.name)`, which is safe for a
  chat that exists (item 15's plan, `INSERT OR IGNORE`), then `onOpenChat(contact.id)` at once; nothing is sent to
  the contact, and the chat joins the chat list only once it has a message (AC-12).
- `onCleared` calls `SearchRepository.clear()`, so a late answer is dropped.
- `toString` of every state class prints counts and flags only (AC-23).

#### The search screen (`chats/search/SearchScreen.kt`, `SearchRows.kt`)

- **The header** (DESIGN ChatsSearch): `surfaceContainerHigh` with a bottom radius of 28, holding `ZapSearchField`
  (back spoken "Close search", the query, clear spoken "Clear search") and a row of `FilterChip`s All, Photos, Links,
  Docs, the selected one with a check (spoken "Photos, selected" / "Photos, not selected"). The field is focused and
  the keyboard shown when the screen opens (`FocusRequester` in a `LaunchedEffect(Unit)`), not after a return from a
  chat.
- `ZapWavyProgress(null)` under the header while `searching`, 4 dp high.
- **Before typing** (blank query, All): the hint "Search chats, contacts and messages" in `bodyLarge`
  `onSurfaceVariant`, centred near the top.
- **The list:** one `LazyColumn` with a `rememberSaveable` `LazyListState`, so Back from a chat returns to the same
  scroll (the entry keeps its saveable state, spec question 4). Sections, each with a `SectionHeader` ("Chats",
  "Contacts", "Messages"; `titleSmall` `primary`, spoken as a heading):
  1. chat rows: `ChatRow(row, …, nameMatch = range, archivedLabel = archived)`; a tap is `onOpenChat(chat)`;
  2. contact rows (`ContactRowView`): `ShapeAvatar`, the name with its match bold `primary`, the number under it in
     `onSurfaceVariant`; spoken "{name}, contact, start a chat";
  3. hit rows (`HitRowView`, 76 dp): the chat's avatar, the chat's name (with "Archived" when archived) and the time
     in the chat list's time words, and `SnippetText`; a 48 dp thumbnail at the end with `BlurredPreview` where the
     hit is a photo, video or document with a preview. A tap is `onOpenChat(chat, at = MessageRef(chat, id))`.
- **`SnippetText`:** two lines, ellipsised. The text is the snippet's prefix plus the message drawn with
  `parseMarkup` and `markupText`; the match ranges are taken again over the drawn text, because the markup marks
  are gone from it: `MessageMatch.ranges(drawn, query)`, shifted by the prefix, bold `primary` (`SpanStyle(fontWeight
  = Bold, color = primary)`). A media hit opens with its preview words ("Photo · ", from the conversation's words for
  `kind`). With `onTextLayout`, when the first match starts after the end of line 1, the text is drawn again from
  `leadIn(snippet, match)` with "…" in front (spec "the … start").
- **Under Photos:** the hits as `MediaGrid` under the "Messages"-less list (the grid is the whole list), each tile
  opening the chat at that message; spoken "Photo from {chat}, {time}" (or "Video", "GIF").
- **The footer** as the last item: "More results: refine your search" or "Showing the newest 50 photos" ("… links",
  "… documents"), `bodyMedium` `onSurfaceVariant`, centred.
- **Empty and failed:** `EmptyState` with the spec's words; failed has a "Try again" button calling `retry()`.
- **Back:** the system back or the header's back pops `SearchKey`; Chats shows as it was (its own list state is
  kept by its entry), with the bar's text empty because the search screen's state goes with its entry.
- **The keyboard** hides when the list is scrolled (`nestedScroll` that calls `keyboard.hide()` on the first drag).

#### The Archived screen's search

- `ArchivedScreen` (item 17's) gets a `Search` action in `ZapSubScreenBar`, spoken "Search", calling `onOpenSearch`:
  the same search screen, over Archived, so Back returns to Archived. Whichever of items 17 and 18 is built second
  adds this to the other's layout.

#### In-chat search (`ConversationViewModel.kt`, `ChatSearchBar.kt`, `ConversationScreen.kt`)

- **The overflow** on `TopBar`: `MoreVert` at the end, spoken "More options", opening `ZapMenu` with "Search" and
  "Starred messages". Hidden while selecting (the selection bar replaces the top bar already).
- **State:** `InChatSearchUi(query, day: LocalDate?, search: InChatSearch?, current: ChatMessage?)` in
  `ConversationUiState.search`, null when not searching. `query`, `day` and the current hit's id are kept in the
  view model's `SavedStateHandle` (AC-21).
- **Sending:** from the first character, after the pause; `day` alone (blank query) sends at once. The view model
  calls `searchChat(chat, query, day?.let { DayRange.of(it, zone) })` and builds part 1's `InChatSearch` from
  `chatResults`; a blank query with no day clears it and sends nothing.
- **Moving:** `older()` and `newer()` take part 1's `InChatSearch.older()` / `newer()` and call
  `repository.jumpTo(chat, MessageRef(chat, hit.id))`; the screen's existing `LaunchedEffect(state.jump)` centres it,
  with no 1.5 s highlight (the ring is the mark here). A new answer starts at the newest hit and jumps to it.
- **The capped notice:** when `capNoticeShown` turns true, the snackbar "Only the newest 80 matches", once.
- **The bar** (`ChatSearchBar`), in place of `TopBar` with the same cross-fade the selection bar uses:
  `ZapSearchField` (back spoken "Close search", clear spoken "Clear search", placeholder "Search"), then a 48 dp
  `ZapIconButton` with `CalendarMonth`, spoken "Search by date". Under the field, when a day is picked, an
  `InputChip` with the day ("Nov 12", the chat list's short date) and a trailing ×, spoken "Nov 12, remove date".
- **The date picker:** `ZapDatePicker`, opened by the date button, starting on the picked day or today; OK sets
  `day`, Cancel changes nothing.
- **The toolbar:** `ZapSelectionToolbar` in the composer's place, with `toolbarRoom` as selection uses, holding the
  label and two items: up (`KeyboardArrowUp`, "Previous match", `enabled = canOlder`) and down
  (`KeyboardArrowDown`, "Next match", `filled = true`, `enabled = canNewer`) (DESIGN ChatSearch). The label is "4 of
  5", "80 of 80+", "No results", "No messages on Nov 12" or "Couldn't search", spoken "Hit 4 of 5" for a count. The
  composer and the jump-to-newest button are hidden while searching. With a blank query and no day, the toolbar is
  not shown.
- **Highlights:** for each bubble on screen while `search != null` and the query is not blank, `marks =
  MessageMatch.ranges(drawnText, query)` over the text `MarkupBody` draws (a caption for media); the current hit's
  bubble also gets `current = marks.first()`, drawn with `matchRing`. The ranges are worked out in the bubble's
  `remember(drawn, query)`, not in the view model, because only the screen knows the drawn text. A current hit with
  no range in its drawn text (a contact card's name, a place) gets `ringWhole = true`: a 2 dp `tertiary` border on
  the bubble's shape. With a day and a blank query, the current bubble is ringed whole and nothing is marked.
- **TalkBack:** the current bubble's description gains "match" before and after the matched words ("…, match,
  parking code, match, …"); others are read as before.
- **Closing:** back (system or the field's), clears the search (`clearChat()`), `search = null`; the top bar and the
  composer come back, the highlights go, the list stays where it is (AC-16). Opening the overflow's Search again
  starts empty.
- Selecting a message while searching is not offered: a long press does nothing until search closes, so the two
  toolbars never meet.

#### Opening at a target (`ConversationViewModel.kt`, `ConversationScreen.kt`)

- `Factory.create(chatId, at)`. With `at`, `init` calls part 1's `repository.openAt(chat, at)` instead of `open`,
  and sets `openAt` to `OpenAt.Message(at.id)`, so the existing first-scroll code does not move to the newest or the
  unread divider. `onCleared` still calls `close`.
- `OpenAt` gains `Message(id)`; the first-page `LaunchedEffect` skips its scroll for it and leaves it to the jump.
- `ConversationScreen` already handles the jump: `Loading` shows `JumpLoading` at the top, `Ready` centres without
  animation on first open and with it after (`centre(index, smooth = opened)`) and sets `pointedOut` for 1.5 s,
  which shows without fading under reduced motion (item 11). `Missing` shows "This message isn't available
  anymore" over the newest messages. `Failed` shows "Couldn't open this message. Try again." when the jump came from
  `at` or a Starred tap, and item 11's "Couldn't load older messages. Try again." for a quote jump: the view model
  remembers which started it (`jumpSource`).
- The route collects the shell's `pendingJump` for its chat, calls `jumpTo`, then `takeJump`.

#### The Starred screens' view model (`conv/starred/StarredViewModel.kt`)

`@HiltViewModel` with `@AssistedInject` `Factory.create(chat: String?)`, over `StarredRepository`, `ChatRepository`
and `Names`.

- `init` calls `load()`. State: `StarredUi(chat: ChatId?, chatName: String?, query: String, searching: Boolean,
  list: StarredList, state: StarredState, offline: Boolean, cards: List<StarredCard>)`, where `cards` are the shown
  items of part 1's `StarredList` with `singleBubble(…)` built for each and the header words.
- `query` and `searching` live in `SavedStateHandle`. Filtering is part 1's `StarredList` and runs on each key, with
  no pause (the cards are in memory).
- **Unstar:** `unstar(ref)` adds it to `pending` and shows the snackbar "Unstarred" with "Undo"
  (`SnackbarDuration.Short`). `undo(ref)` removes it from `pending` and sends nothing. When the snackbar closes
  without Undo (`SnackbarResult.Dismissed`), `send(ref)` calls `StarredRepository.unstar(ref)`; a `Failed` result
  shows "Couldn't unstar. Try again." (AC-19). Two unstars in a row: the first snackbar's close sends the first.
- **Leaving:** `onCleared` calls `sendDue()`, which sends every `due()` ref, so an unstar is sent when the owner
  leaves (spec). The view model is cleared when its entry leaves the back stack, not on rotation
  (`rememberViewModelStoreNavEntryDecorator`). `unstar` is not a suspend call and its work runs in the application
  scope, so it finishes after the screen is gone. A killed process sends nothing, as the spec says.
- `offline` from `StarredRepository.offline`: Unstar is shown disabled with the supporting text "You're offline".
- `open(card)`: for the global screen, the shell's `open(chat, at)`; for a chat's, the shell's starred pop with a
  `pendingJump` (question P2-3).

#### The Starred screens (`conv/starred/StarredScreen.kt`)

- **The bar:** `ZapSubScreenBar` (item 17's) with back, "Starred", the chat's name as subtitle on a chat's screen
  (item 17's bar gains `subtitle: String? = null` if it has none), and a `Search` action, spoken "Search starred
  messages". The action swaps the bar for `ZapSearchField` (placeholder "Search starred messages"); its back closes
  the search and clears the query.
- **The cards** (DESIGN Starred), in a `LazyColumn`, 16 dp apart: radius 24, `surfaceContainerLowest`, a 1 dp
  `outlineVariant` border. The header: a 24 dp `ShapeAvatar` of the sender, "Sender › Chat" in `labelLarge` (part 1's
  words, "You" on either side), the date in the chat list's time words at the end in `labelMedium`
  `onSurfaceVariant`. Under it, `ConvBubble(card.bubble, time, description, inert = true)` on the chat's doodle
  background as message info's preview draws it, with the star in the meta row. A voice note's play button does
  nothing (`inert`).
- **A tap** on a card is `open(card)`. **A long press** opens `ZapMenu` with "Unstar" (disabled with "You're offline"
  while offline). TalkBack: the card is one node, "Starred message from {sender}, {date}, {text or preview words}",
  with a custom action "Unstar".
- **States:** `Loading` shows `ZapWavyCircularProgress(null)` centred; `Failed` shows `EmptyState` "Couldn't load
  starred messages. Try again." with "Try again" calling `load()`; an empty list shows "No starred messages" (a
  chat's: "No starred messages in this chat") with "Tap Star on a message and it shows up here." (item 11 is built,
  spec 022); no match shows "No starred messages match “{query}”".
- The snackbar host sits at the bottom with the navigation bar inset.

#### Strings

- `feature/chats` (`strings.xml`): `search_placeholder` "Search chats and messages", `search_hint` "Search chats,
  contacts and messages", `search_scope_all` / `_photos` / `_links` / `_docs`, `search_section_chats` / `_contacts`
  / `_messages`, `search_archived` "Archived", `search_more` "More results: refine your search", `search_newest_50`
  with the three kinds, `search_no_results` "No results for “%1$s”", `search_no_kind_query` and `search_no_kind` for
  the three kinds, `search_failed` "Couldn't search. Try again.", `search_retry` "Try again", `search_close` "Close
  search", `search_clear` "Clear search", `search_contact_spoken` "%1$s, contact, start a chat",
  `search_tile_spoken` "%1$s from %2$s, %3$s", `chats_more` "More options", `chats_starred` "Starred messages",
  `scope_selected` "%1$s, selected", `scope_not_selected` "%1$s, not selected".
- `feature/conversation` (`strings.xml`): `conv_more` "More options", `conv_search` "Search", `conv_starred_messages`
  "Starred messages", `conv_search_date` "Search by date", `conv_search_day_remove` "%1$s, remove date",
  `conv_search_count` "%1$d of %2$d", `conv_search_count_plus` "%1$d of %2$d+", `conv_search_count_spoken` "Hit %1$d
  of %2$d", `conv_search_none` "No results", `conv_search_no_day` "No messages on %1$s", `conv_search_failed`
  "Couldn't search", `conv_search_previous` "Previous match", `conv_search_next` "Next match", `conv_search_capped`
  "Only the newest 80 matches", `conv_search_match` "match", `conv_open_failed` "Couldn't open this message. Try
  again.", and for Starred: `starred_title` "Starred", `starred_search` "Search starred messages", `starred_empty`
  "No starred messages", `starred_empty_chat` "No starred messages in this chat", `starred_empty_line` "Tap Star on
  a message and it shows up here.", `starred_no_match` "No starred messages match “%1$s”", `starred_failed`
  "Couldn't load starred messages. Try again.", `starred_unstarred` "Unstarred", `starred_undo` "Undo",
  `starred_unstar_failed` (reuses `conv_unstar_failed`), `starred_offline` "You're offline", `starred_card_spoken`
  "Starred message from %1$s, %2$s, %3$s", `starred_from_to` "%1$s › %2$s".

#### Order of work

On `feature/search-screens`, each step leaving the build green:

1. **Design system:** `ZapLargeTitleBar`'s two slots, `ZapSearchBar` and `ZapSearchField`, `ZapMenu` (if item 17 has
   not built it), `ZapDatePicker`, the toolbar's label and `enabled`, `markupText`'s marks and `matchRing`,
   `MediaGrid`; their screenshot tests.
2. **The shell:** `SearchKey`, `StarredKey`, `ConversationKey.at`, `open(chat, at)`, `pendingJump`; `MainShellTest`.
3. **Opening at a target:** `Factory.create(chatId, at)`, `OpenAt.Message`, `jumpSource`, the route's
   `pendingJump`; `ConversationViewModelTest`.
4. **The search screen:** `SearchViewModel`, `SearchScreen`, `SearchRows`, the Chats bar and overflow, Archived's
   action; their tests and screenshots.
5. **In-chat search:** the overflow, `ChatSearchBar`, the toolbar, the highlights; their tests and screenshots.
6. **The Starred screens:** `singleBubble`, `StarredViewModel`, `StarredScreen`; their tests and screenshots.
7. **Hands-on** on the owner's phone in "You" and the contact chat named for items 13 to 15, the TalkBack and 200 %
   pass, the log check and the speed measure, written in build.md; DESIGN, the system reviews, `CLAUDE.md`'s test
   counts.

#### Risks, part 2

- **The search screen as its own entry** departs from DESIGN's "ChatsKey (search expanded)" (question P2-1). M3E's
  `ExpandedFullScreenSearchBar` draws in its own window over everything, so a chat opened from a hit would open
  under it, and Back from the chat could not return to the search as it was. Its own entry keeps the results and the
  scroll in the back stack.
- **Highlights over markup:** ranges are worked out over the drawn text, so a match across a formatting mark
  (`*par*king`) is found in the drawn "parking" but not by the core in the stored text, and the reverse. The core's
  hits decide which bubbles are hits; the marks are only drawn where the drawn text matches. Tests pin both cases.
- **Many highlights in a long chat:** `MessageMatch.ranges` runs per bubble when it is composed; it is linear in the
  text and remembered per text and query.
- **Two toolbars and the snackbar:** selection is off while searching, so only one toolbar shows; the snackbar
  already rises by `toolbarRoom`.
- **Unstar on leaving:** it hangs on `onCleared` running when the entry leaves and not on rotation; a test rotates
  with a pending unstar and checks nothing is sent, and another pops the entry and checks it is.
- **Item 17's pieces:** `ArchivedKey`, `ZapSubScreenBar` and the filter row are in item 17's part 2, not agreed yet.
  If they change, this part follows them; if item 17 builds `ZapMenu` under another name, this part uses that.

#### Proof, part 2

| Criterion | Shown by |
|---|---|
| AC-1 | `ChatsScreenshotTest.searchBar` (dark, light, 200 %, right to left) against DESIGN Chats; `ZapSearchBarScreenshotTest` |
| AC-2 | `MainShellTest`: `openSearch` over Chats and over Archived, Back to each; `SearchScreenTest.opensFocusedWithAllSelected` |
| AC-3 | `SearchViewModelTest.sectionsInOrder`; `SearchRowsTest.snippetLeadIn`, `snippetPrefixes`, `labelWords`; `SearchScreenshotTest` against DESIGN ChatsSearch (dark, light, right to left, 200 %) |
| AC-4 | `SearchViewModelTest.oneCharacterSendsNothingUnderAll`, `oneCharacterUnderAScopeSendsBlank` |
| AC-6 | `SearchViewModelTest.scopeSendsAtOnce`; `SearchScreenshotTest.photosGrid`; `MediaGridScreenshotTest` |
| AC-7, AC-8 | `SearchScreenTest`: the footers, the empty words for each scope, failed with Try again sending again |
| AC-9 | `SearchScreenTest.archivedLabel`; the data side is part 1's |
| AC-10 | `MainShellTest.hitOpensOverSearchAndBackReturns`; `SearchScreenTest.scrollKeptAfterBack`; `ConversationViewModelTest.openAtCallsOpenAt` |
| AC-11 | `ConversationViewModelTest.missingTarget`, `failedTargetSaysCouldNotOpen`, `quoteJumpKeepsItsWords` |
| AC-12 | `SearchViewModelTest.contactRowEnsuresAChatAndSendsNothing` |
| AC-13 | `ConversationViewModelTest.inChatSearchSendsFromOneCharacter`, `olderAndNewerJump`; `ConversationScreenTest.toolbarEnds`; `MarkupTextTest.marks`; `ChatSearchScreenshotTest` against DESIGN ChatSearch |
| AC-14 | `ConversationViewModelTest.cappedNoticeOnce` |
| AC-15 | `ConversationViewModelTest.dayWithAndWithoutText`; `ConversationScreenTest.datePickerSetsTheChip`, `chipRemovesTheDay`; `ZapDatePickerTest.noFutureDays` |
| AC-16 | `ConversationScreenTest.closingRestoresBarAndComposer`; part 1's `InChatSearchTest.newMessagesAreNotCounted` |
| AC-17 | `MainShellTest`: Starred from Chats and from a chat, a tap from each (question P2-3); `StarredViewModelTest.filters`; `StarredScreenshotTest` against DESIGN Starred (dark, light, right to left, 200 %) |
| AC-18 | `StarredViewModelTest.changesFromThePhone` on `FakeStarredRepository` |
| AC-19 | `StarredViewModelTest`: undo sends nothing, dismissed sends, leaving sends, rotation sends nothing, offline disables, failed says so |
| AC-20 | `StarredScreenshotTest.empty`, `emptyChat`, `failed`; `StarredViewModelTest.retry` |
| AC-21 | `SearchScreenTest` and `ConversationScreenTest` with `StateRestorationTester`: query, scope, day and current hit kept |
| AC-22 | Hands-on checklist row: TalkBack and 200 % on the three screens; `*ScreenshotTest` at 200 % shows nothing clipped |
| AC-23 | `SearchUiLoggingTest` (`SearchUi`, `InChatSearchUi`, `StarredUi`, `StarredCard`); hands-on log check |
| AC-24 | Hands-on: the time from the pause to results on the owner's archive, in build.md |

Commands: module first (`:core:designsystem`, `:feature:chats`, `:feature:conversation`, `:app`: compile, detekt,
unit tests, `verifyRoborazziDebug`), then `spotlessCheck detekt lint test verifyRoborazziDebug`, then the hands-on
runs. Screenshots are recorded with `recordRoborazziDebug` and compared by eye with docs/design/screens/ before they
are committed.

#### Rejected alternatives, part 2

- **M3E's expanded `SearchBar` for the search screen:** it opens in its own window, so a chat opened from a hit
  would be under it (question P2-1).
- **M3E `AppBarWithSearch` on Chats:** it takes the large title's place (DESIGN §15 row 23 leaves it to this item).
- **A second copy of a chat over its own Starred screen:** two conversations of one chat would hold two windows of
  it, and the shell keeps one conversation (question P2-3).
- **Working out highlight ranges in the view model:** only the screen knows the drawn text, after markup.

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

From part 2 (2026-12-25):

- **P2-1. Expanded search as its own screen.** DESIGN draws expanded search as Chats' search bar grown to full screen
  (`ChatsKey (search expanded)`, M3E's expanded `SearchBar`). That expanded bar opens in its own window above
  everything, so a chat opened from a hit would sit under it, and Back from the chat could not return to the search
  as it was (spec question 4). Recommendation: draw it as its own screen (`SearchKey`) that grows out of the bar with
  a shared-element animation, looks the same as the mock, and keeps its results and scroll under an opened chat;
  DESIGN's screen table and §8 are corrected when it is built.
  **Answer (owner, 2026-12-25):** yes.
- **P2-2. The search bar when scrolling.** The spec says it scrolls away with the title and "comes back when the list
  is pulled down". Recommendation: it comes back as soon as the list scrolls down by any amount, like the nav bar,
  while the large title only returns at the top, so search is one short scroll away from anywhere in the list.
  **Answer (owner, 2026-12-25):** yes; the spec's wording is made plain, with a Revisions entry.
- **P2-3. A tap on a chat's own Starred screen.** The chat is already open under that screen. Recommendation: the
  Starred screen closes and that same chat moves to the message, as part 1 planned, so the chat keeps what it has
  loaded and there is never a second copy of it. Back from the chat then goes to wherever the chat was opened from,
  not back to Starred; the spec's "Back returns to where the owner came from" gets a revision for this one case. The
  global Starred screen is unchanged: Back from a chat opened there returns to it.
  **Answer (owner, 2026-12-25):** yes; the spec is revised, with a Revisions entry.
- **P2-4. EGM review of part 2:** run it in this cloud session before you agree part 2, as for part 1 (the add-on is
  installed for this session only)? Recommendation: yes.
  **Answer (owner, 2026-12-25):** yes; run before part 2 is agreed.

## Decided while building

- 2026-12-24, before building (change 022's plan, "Going to a message"): item 11 is built first and brings `jumpTo`,
  `clearJump`, `Jump`, `LoadUntil`, `HistoryUnavailable`, `SetStar`, `StarChanged` and `StarEvent`. It corrects "Opening a chat at a
  message", rule 5: an older page without the target may answer an earlier request, so the jump stays `Loading`; only
  `Unavailable` or the 10 s end it.
