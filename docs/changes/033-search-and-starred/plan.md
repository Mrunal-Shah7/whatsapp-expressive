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

**Status of part 2:** Agreed (owner, 2026-12-25: go ahead on every recommendation). **EGM review of part 2:** plan 2026-12-25: 7 blocker, 36 major, 40 nit; 81 fixed, 0
contested, 2 escalated (questions E-1, E-2), 0 declined. **Branch:** `feature/search-screens` from `main`, after part
1's three branches and items 15 and 17 (both parts) have merged.

Checked against `main` at `24a1b72`, with the overhaul merged (PR 130) and item 11 built (PR 133, PR 138). Items 15
and 17 and this plan's part 1 are not built yet; part 2 uses their types as their agreed plans name them, item 17's
part 2 as merged in PR 144 included. Folders:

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

- **Part 1 and item 11:** item 11 was built after part 1 was agreed and already brings `MessageRef(chat, id)`
  (`model/Composer.kt`), `StarEvent` (`model/StarEvent.kt`), `ConversationRepository.jumpTo(ref: MessageRef)` and
  `clearJump(chat)`, and `Jump(ref, state)` with `JumpState` (`data/ConversationStore.kt`); "Decided while building"
  records it. Part 1's rows that would create these reuse them instead, and part 2 calls them as they are:
  `jumpTo(ref)`, one argument. Part 1's own additions (`openAt`, `StarredRepository`, `SearchRepository`) stay new.
- `ChatsScreen` draws `ZapLargeTitleBar(title, state, modifier, subtitle)` (`ds/component/ZapLargeTitleBar.kt`),
  whose height follows one `exitUntilCollapsedScrollBehavior`, pull to reconnect and a `LazyColumn` of `ChatRow`s
  under `Modifier.nestedScroll(navBarScroll).nestedScroll(titleBarState.nestedScrollConnection)`. The title bar has no
  slot for actions, and Chats has no overflow menu. Item 17's part 2 adds `ZapFilterRow`, fixed under the title bar
  (it does not scroll away), the selection bar that cross-fades over the title bar and the filter row, `ArchivedKey`
  with `ZapSubScreenBar` (`ds/component/ZapSubScreenBar.kt`, back, title, optional actions), and the shell's
  holders `ChatsHooks(scroll, bottom, onOpenChat, onOpenArchived, onOpenLabels, onSelecting, onTop)` and
  `ArchivedExits(onBack, onOpenChat, onOpenLabels, onTop)`. Its selection overflow is item 11's `MessageMenu`.
- `ChatRow(row: ChatRowUi, formats: TimeFormats, modifier, onClick)` (`chats/ChatRow.kt`) always applies
  `sharedAvatar("avatar-$id")`; rows are built by `toRow(summary, activity, nowMs, zone, draft, blocked)`
  (`chats/ChatRows.kt`) and spoken by `rowDescription(row, timeText, res)` (`chats/RowDescription.kt`). The chat
  list's time words are `timeLabel` and `TimeFormats` in `chats/TimeLabel.kt`; the chat list's preview words for
  a message are the core's `summary` ("Photo", "Voice message", a file's name).
- The conversation's `TopBar` (`conv/TopBar.kt`) is back, avatar, name and status line in a `surfaceContainer` with a
  bottom radius of 28; the `PinnedBanner` sits inside its column under the title row. There is no overflow menu.
  `ConversationScreen` cross-fades `SelectionBar` and `TopBar`, hides the composer while selecting, and places
  `ZapSelectionToolbar` with `toolbarRoom`, padding the snackbar host by the same.
- **Jumps** (item 11): `conv/Jumping.kt` has `JumpLoading` and `LazyListState.centre(index, smooth)`. In the private
  `MessageList` of `ConversationScreen.kt`, `LaunchedEffect(state.jump)` centres a `Ready` jump with `smooth =
  !reduce` and then sets `pointedOut` for `HIGHLIGHT_MS` + `POINTED_SPARE_MS` (1.5 s + 0.3 s), and the opening
  effect on `state.openAt` scrolls once to the newest message or the unread divider, guarded by a saveable `opened`.
  Jumps start from a quote tap, the pinned banner and a reply from the viewer.
- `ConversationViewModel` is `@AssistedInject` with `Factory.create(chatId)`, has no `SavedStateHandle`, and its
  `init` calls `repository.open(chat)`; it builds `Names(contacts, ownIds, you, unknown)` from
  `ConversationRepository.contacts` and `ownIds` and its `conv_you` and `conv_unknown` strings. `Names` is in
  `core:data`; its `number(id)` is private and `formatPhone` internal.
- The shell's slots: `chats: (NestedScrollConnection, Dp, (ChatId) -> Unit)` and `conversation: (String, Boolean,
  ConversationExits)`, where `ConversationExits(onBack, onOpenViewer, onForward, onInfo)`; `ConversationRoute(chatId,
  onTop, onBack, onOpenViewer, onForward, onInfo)` makes its view model with `key = chatId`. Entries use
  `fromTheSide` (`forward`/`back`) or `throughEachOther` (`fadeThrough`) from `ZapScreenTransitions`
  (`ds/motion/ZapScreenTransitions.kt`), which has only those three. `openViewer` and `openInfo` compare whole
  `ConversationKey`s; `openForward` already compares `chatId`.
- `ZapSelectionToolbar(items)` (`ds/expressive/SelectionToolbar.kt`) is icons only; `ToolbarItem` has `icon`, `label`,
  `filled`, `dimmed`, `iconFilled`, `onClick`, and a dimmed item still takes taps.
- `ConvBubble(…, inert = true)` (`conv/BubbleContent.kt`) draws a bubble that takes no tap; message info's preview
  uses it. `MessageInfoViewModel.bubble(message, names)` (private) builds the one `ConvItem.Bubble` with `items(…)`,
  with no marks, so `starred` is false there. `MarkupBody` (private in `BubbleContent.kt`) is a `Text` of
  `markupText(spans, accent, quoteBar)` (`ds/component/MarkupText.kt`) with no `onTextLayout`; `parseMarkup`'s
  spans keep no offsets into the source text.
- `MessageMenu` (`ds/component/MessageMenu.kt`) is a plain M3 `DropdownMenu` over `MenuItem(label, icon, dimmed,
  onClick)`; `SelectionBars.kt` and the viewer use it. No expressive menu exists yet (DESIGN §15 row 29).
- `EmptyState(icon, title, body, modifier, actionLabel, onAction)` (`ds/component/Cards.kt`), `BlurredPreview(bytes,
  icon)`, `MediaChip(text)` (`ds/component/MediaBadge.kt`), `ShapeAvatar`, `ZapTonalIconButton`, `ZapIconButton`,
  `ZapWavyProgress` and `ZapWavyCircularProgress` exist. `ZapSharedTransition.kt` has `sharedAvatar` and
  `sharedMedia` only. The icons Search, MoreVert, CalendarMonth, KeyboardArrowUp, KeyboardArrowDown, Close, Image,
  Link, Description, Check, Star, Error and ArrowBack are vendored; no icon is added.
- `conv/Words.kt`'s `ConvFormats` has `shortDay(day)` ("Nov 12", pattern `dMMM`); `conv/` has `media_photo`,
  `media_video`, `media_gif`, `conv_more` "More options", `conv_starred` "Starred", `conv_unstar` "Unstar",
  `conv_unstar_failed` and `conv_away` "You're offline", and `fwd_search_close` "Close search".

#### Files that change, part 2

| File | Change |
|---|---|
| `ds/component/ZapLargeTitleBar.kt` | edited: `actions: @Composable RowScope.() -> Unit = {}`, a `Row` at the bar's top end in a 64 dp row under the status bar, 8 dp from the edge, so it stays put while the title collapses; the title's end padding grows by the row's measured width |
| `ds/component/ZapScrollAway.kt` | new: "The Chats top bar" |
| `ds/expressive/ZapSearchBar.kt` | new: `ZapSearchBar(placeholder, onOpen, modifier)`, the collapsed M3E `SearchBar` with `SearchBarDefaults.InputField`, read-only, a leading search icon and the placeholder; a tap calls `onOpen`. `ZapSearchField(value, onValueChange, placeholder, clearLabel, modifier, container: Boolean, focusRequester)`: a `BasicTextField` row (the query, `bodyLarge`, and a clear `ZapIconButton` while it has text), 48 dp high; `container = true` draws it in a `surfaceContainerHighest` pill with a full radius, `false` draws no container. Text past 200 characters is cut to 200 as it is typed or pasted. The IME action is Search and hides the keyboard. Back is not part of it; each screen places its own. `ForwardScreen`'s private field is left as it is |
| `ds/expressive/ZapMenu.kt` | new (item 17 uses `MessageMenu`, so nothing else builds it): `ZapMenu(expanded, onDismiss, items: List<MenuItem>)`, M3E's `DropdownMenuPopup` holding one `DropdownMenuGroup` (`MenuDefaults.groupShape(0, 1)`), each item a `DropdownMenuItem` with `shapes = MenuDefaults.itemShape(index, count)`, under `@OptIn(ExperimentalMaterial3ExpressiveApi::class)`. If the BOM's Material 3 lacks these, the plain `DropdownMenu` with a 16 dp container radius, recorded in build.md |
| `ds/component/MessageMenu.kt` | edited: `MenuItem` gains `enabled: Boolean = true` (drawn at 38 % and takes no tap, unlike `dimmed`) and `supporting: String? = null` (a second line, `bodySmall` `onSurfaceVariant`); `MessageMenu` draws both. Its callers are unchanged |
| `ds/expressive/ZapDatePicker.kt` | new: "In-chat search", the date picker |
| `ds/expressive/SelectionToolbar.kt` | edited: `label: String? = null`, drawn before the items (`labelLarge`, a polite live region, `labelSpoken: String?` as its content description), and `ToolbarItem.enabled: Boolean = true` (38 %, no tap) |
| `ds/component/MarkupText.kt` | edited: `markupText(…, marks: List<IntRange> = emptyList(), current: IntRange? = null)`: `SpanStyle(background = tertiaryContainer, color = onTertiaryContainer)` over each mark, and `SpanStyle(color = onTertiary)` over `current` (its fill is `matchRing`'s); offsets are into the drawn text |
| `ds/component/MatchRing.kt` | new: `Modifier.matchRing(layout: TextLayoutResult?, range: IntRange?)`: draws `layout.getPathForRange(range)` filled `tertiary` behind the text, then a 2 dp `tertiary` stroke 2 dp outside it; nothing when either is null |
| `ds/component/MessageBubble.kt` | edited: `ring: Boolean = false`, a 2 dp `tertiary` border on the bubble's own shape |
| `ds/component/MediaGrid.kt` | new: `MediaTileUi(key, thumbnail: ByteArray?, video: Boolean, durationText: String?, starred: Boolean, spoken: String)`, `MediaTile(tile, shape, onTap)` (`BlurredPreview(thumbnail, null)`, a `MediaChip(durationText)` at the bottom start for a video, a 16 dp `Star` at the top end when starred, one node spoken `spoken`) and `mediaTileShape(index, count, columns = 3)`: radius 6, except 20 at the grid's four outer corners (first row's first and last tile, last row's first and last) (DESIGN MediaDocs); the later media screen (item 21) reuses them |
| `ds/component/Cards.kt` | edited: `EmptyState` draws no body line when `body` is blank |
| `ds/component/ZapSharedTransition.kt` | edited: `Modifier.sharedSearch()`, `sharedBounds` with the key `"search"` and `zapSpatial` bounds, as `sharedAvatar` does; nothing under reduced motion or outside the shell |
| `ds/motion/ZapScreenTransitions.kt` | edited: `fade: () -> ContentTransform`, a cross-fade at the default speed with no scale; a cut under reduced motion |
| `ds/component/TimeLabel.kt` | moved from `chats/TimeLabel.kt`, unchanged but for its package, so the Starred cards can use the chat list's time words; `TimeLabelTest` moves with it; the chats files that import it are updated |
| `chats/ChatsScreen.kt` | edited: "The Chats top bar"; `ChatsRoute` gains `onOpenSearch` and `onOpenStarred` |
| `chats/archived/ArchivedScreen.kt` (item 17's) | edited: "The Archived screen's search" |
| `chats/search/SearchViewModel.kt` | new: "The search screen's view model" |
| `chats/search/SearchScreen.kt` | new: "The search screen", with `SearchRoute(onBack, onOpenChat: (ChatId, MessageRef?) -> Unit)` |
| `chats/search/SearchRows.kt` | new: `ContactRowView`, `HitRowView`, `SnippetText`, `SectionHeader`, `kindWord(kind)` |
| `chats/ChatRow.kt` | edited: `nameMatch: IntRange? = null` (bold `primary`), `archivedLabel: Boolean = false`, `avatarKey: String? = "avatar-${row.id}"` (no shared avatar when null) |
| `chats/RowDescription.kt` | edited: `rowDescription(row, timeText, res, archived: Boolean = false)` adds "Archived" after the name |
| `android/feature/chats/src/main/res/values/strings.xml` | edited: "Strings" |
| `data/search/SearchRepository.kt` (part 1's) | edited: `val known: StateFlow<Map<String, KnownChat>?>` (item 15's `bridge.known`), `fun ensureChat(chat: String, name: String)` (sends item 15's `FfiCommand.EnsureChat`), `fun number(id: String): String` (`formatPhone` of the id's digits), so `feature:chats` never sees `CoreBridge`; `testing/FakeSearchRepository.kt` records `ensureChat` and takes `known`; `SearchRepositoryTest.ensureChatSendsEnsureChat` |
| `shell/MainShell.kt` | edited: "The shell" |
| `conv/ConversationViewModel.kt` | edited: `@Assisted at: MessageRef? = null` as the last constructor parameter and `Factory.create(chatId, at)`; the overflow, in-chat search and opening at a target. Tests that build it directly keep compiling through the default |
| `conv/ConversationUiState.kt` | edited: `search: InChatSearchUi?`, `overflow: Boolean`, `jumpSource: JumpSource?`; `OpenAt.Message(id)` |
| `conv/ConversationScreen.kt` | edited: `ConversationRoute` gains `at`, `onOpenStarred`, `pendingJump` and `onJumpTaken`; the search bar in place of `TopBar`, the toolbar in place of the composer, `BubbleFind` passed to each bubble, the jump effect's smoothness and highlight ("Opening at a target") |
| `conv/TopBar.kt` | edited: a trailing 48 dp `ZapIconButton` (`MoreVert`, spoken `conv_more`) opening `ZapMenu` with Search and Starred messages |
| `conv/ChatSearchBar.kt` | new: "In-chat search", the bar |
| `conv/BubbleContent.kt` | edited: `ConvBubble(…, find: BubbleFind? = null)` with `BubbleFind(query: String, current: Boolean)`; `MarkupBody` computes the marks, keeps its `TextLayoutResult` with `onTextLayout`, and draws `matchRing`; the bubble's `ring` and the spoken words ("In-chat search", "Highlights") |
| `conv/Items.kt` | edited: `singleBubble(message, names, zone, starred: Boolean = false)`, moved from `MessageInfoViewModel.bubble` |
| `conv/info/MessageInfoViewModel.kt` | edited: calls `singleBubble`; `MessageInfoViewModelTest` is unchanged |
| `conv/starred/StarredViewModel.kt` | new: "The Starred screens' view model" |
| `conv/starred/StarredScreen.kt` | new: "The Starred screens", with `StarredRoute(chat: String?, onBack, onOpen: (MessageRef) -> Unit)` |
| `android/feature/conversation/src/main/res/values/strings.xml` | edited: "Strings" |
| `android/feature/chats/build.gradle.kts`, `android/feature/conversation/build.gradle.kts` | unchanged: both already depend on `core:data`, `core:model` and `core:designsystem` |
| `app/src/debug/kotlin/…/sample/SamplePages.kt` | edited: the new slot shapes |
| tests | "Proof, part 2", and "Existing tests and images that change" |
| `docs/design/DESIGN.md` | edited when built: §8's Search row names `ZapSearchBar` and the search screen; the screen table's ChatsSearch row reads `SearchKey`; §15 rows 13, 23 and 29 record what this item chose |
| `docs/system-review/02-chat-list-and-organization.md`, `03-conversation-and-messaging.md` | edited when built: the screens |
| `docs/changes/033-search-and-starred/build.md` | edited when built: the hands-on runs, the log check and the speed measure |
| `CLAUDE.md` | edited when built: the test and image counts |

#### The shell (`MainShell.kt`)

- **Keys:** `data object SearchKey : ShellKey`; `data class StarredKey(val chat: ChatId?) : ShellKey`;
  `ConversationKey(chatId: String, at: MessageRef? = null)`.
- **Moves:** `SearchKey`'s metadata is `NavDisplay.transitionSpec`, `popTransitionSpec` and
  `predictivePopTransitionSpec` all `{ moves.fade() }`, with the bar growing into the header through
  `sharedSearch()`. `StarredKey` uses `fromTheSide`.
- **`openSearch()`** pushes `SearchKey` when the top is `ChatsKey` or `ArchivedKey`, and does nothing otherwise.
- **`openStarred(chat: ChatId?)`** pushes `StarredKey(null)` when the top is `ChatsKey`, and `StarredKey(chat)`
  when the top is that chat's `ConversationKey`; otherwise nothing, as `openViewer` guards its top.
- **`open(chat: ChatId, at: MessageRef? = null)`** pops entries until the top is a `ConversationKey`, a
  `TopLevelKey`, `ArchivedKey`, `SearchKey` or `StarredKey(null)`. If the top is then that chat's `ConversationKey`
  and `at` is set, `pendingJump` becomes `at` and nothing is pushed: this is also how a tap on a chat's Starred
  screen works, since `StarredKey(chat)` is popped and the chat is under it (question P2-3). If the top is another
  chat's `ConversationKey`, `ConversationKey(chat, at)` replaces it; otherwise it is pushed. Back from a chat opened
  from the search screen or the global Starred screen therefore returns to it (spec question 4).
- **`pendingJump: StateFlow<MessageRef?>`** and **`takeJump()`**, which sets it back to null.
- `openViewer` and `openInfo` compare `(top as? ConversationKey)?.chatId` with the request's chat, as `openForward`
  does, so a conversation opened at a target still takes them.
- The nav bar shows only when the top is a `TopLevelKey` (and, after item 17, not while Chats is selecting), so it
  is hidden on the search and Starred screens.
- **Slots:** item 17's `ChatsHooks` gains `onOpenSearch: () -> Unit` and `onOpenStarred: () -> Unit`, and
  `ArchivedExits` gains `onOpenSearch: () -> Unit`; the default `chats` and `archived` slots pass them on to
  `ChatsRoute` and `ArchivedRoute`. `conversation` becomes
  `@Composable (ConversationKey, Boolean, ConversationExits) -> Unit`, and `ConversationExits` gains
  `onOpenStarred: () -> Unit`, `pendingJump: StateFlow<MessageRef?>` and `onJumpTaken: () -> Unit`. New: `search:
  @Composable (SearchExits) -> Unit` with `SearchExits(onBack, onOpenChat: (ChatId, MessageRef?) -> Unit)`, by
  default `SearchRoute(…)`, and `starred: @Composable (StarredKey, StarredExits) -> Unit` with `StarredExits(onBack,
  onOpen: (MessageRef) -> Unit)`, by default `StarredRoute(key.chat, …)`. Both exits call `viewModel.open(chat, at)`.
- The class doc's stack rule is rewritten: Chats, then optionally Archived, then optionally the search screen or the
  global Starred screen, then one conversation and what sits over it, including a chat's Starred screen.

#### The Chats top bar (`ChatsScreen.kt`, `ZapScrollAway.kt`)

- **Layout:** a `Column` of `ZapLargeTitleBar` ("Chats", the status subtitle, `actions` = the overflow) and a `Box`
  that holds the list and, drawn over its top, the *scroll-away layer* (`ZapSearchBar` with 16 dp side margins and
  8 dp under it) and, directly under the layer, item 17's `ZapFilterRow`. The layer and the row are outside the title
  bar's 20 dp padded column. The row moves up with the layer's offset but never leaves, so once the search bar has
  gone it sits right under the title bar, fixed, as item 17 has it (decided at merge, 2026-12-25). The list's top
  content padding is the layer's height plus the row's, so neither covers anything at rest.
- **While selecting:** the search bar fades out with item 17's title bar and filter row, and comes back with them.
- **`ZapScrollAwayState`** (`rememberZapScrollAwayState()`, saveable): `height` (set by the layer's measure) and
  `offset` in `-height..0`, with `connection: NestedScrollConnection` whose `onPostScroll(consumed, …)` adds
  `consumed.y` to `offset` and consumes nothing. The layer is drawn at `offset` with `Modifier.layout`. The chain is
  `Modifier.nestedScroll(navBarScroll).nestedScroll(titleBarState.nestedScrollConnection)
  .nestedScroll(scrollAway.connection)`, so the layer sees only what the list itself scrolled: while the title
  collapses, the list scrolls nothing and the layer only rides up under it; once the title is collapsed, the layer
  leaves as the list scrolls up and comes back as it scrolls down by any amount, while the title returns only at
  the top (question P2-2). There is no snapping, and under reduced motion it is the same, since it only follows the
  finger.
- **The overflow:** one 56 dp `ZapTonalIconButton` with `MoreVert`, spoken "More options", opening `ZapMenu` with
  "Starred messages" (`Star` icon, `onOpenStarred`). Later items add rows (spec "Shared pieces").
- **The search bar:** placeholder "Search chats and messages", no avatar chip (spec question 1), `sharedSearch()`
  on it; a tap calls `onOpenSearch`.
- **Why not M3E `AppBarWithSearch`:** "Rejected alternatives, part 2".

#### The search screen's view model (`chats/search/SearchViewModel.kt`)

`@HiltViewModel`, scoped to the `SearchKey` entry, over `SearchRepository`, `ChatRepository`,
`ConversationRepository` (`contacts`, `ownIds`), `Clock`, `ZoneProvider` and `@ApplicationContext` (for the "You"
and unknown names, `search_you` and `search_unknown`). Its `names` is `Names(contacts, ownIds, you, unknown)`, read
when results are worked out. State lives in the view model, which outlives rotation and the keyboard; after the
process is killed the shell starts on Chats, so nothing is restored (spec "Rotation").

- **Input:** `query` (the field's text, at most 200 characters) and `scope`, held as `MutableStateFlow`s.
  `SearchUi.query` shows the text at once; everything else follows the *settled input*: `(query.trim(), scope)`,
  `distinctUntilChanged`, then `debounce(300)` except that a scope change passes at once.
- **The request** for a settled input: none for a blank query under All, or for one character under All; `("",
  scope)` for fewer than two characters under a scope (owner, plan EGM question 2); `(query, scope)` for two
  characters or more. When the request differs from the last one sent, `search(…)` is called; when there is now
  none, `clear()` is called, so `searching` cannot stay true for a request nobody waits for.
- **The results** are part 1's `results(query = request?.query ?: settled query, scope, chats, known, contacts,
  answer, names)`, worked out when the settled input or `SearchRepository.results` changes, and kept otherwise
  (spec "Results do not move while open"): `chats`, `known` and `contacts` are read with `first()` at those moments,
  not combined. With one character under All, nothing is sent and `answer` is null, and part 1's Messages rule
  (two characters or more) means no answer is waited for, so `Empty.NoResults` shows when no chat or contact
  matches (`SearchResultsTest.oneCharacterUnderAllNeedsNoAnswer`, added with part 2).
- **State:** `SearchUi(query: String, scope: SearchScope, results: SearchResults?, rows: SearchRowsUi?, searching:
  Boolean)`. `searching` is true while a request was sent and `SearchRepository.results` is null. `rows` is the
  results made drawable: each `ChatRow` becomes `toRow(summary, activity = null, nowMs, zone, draft = null, blocked
  = false)` with its range and `archived` (no typing or draft line, which would move the results); each hit gets
  its time as `timeLabel(timeMs, nowMs, zone)`; each Photos hit a `MediaTileUi`.
- **Effects:** `effects: Flow<SearchEffect>` with `OpenChat(chat: ChatId, at: MessageRef?)`, which the route turns
  into `onOpenChat`.
- `setQuery(text)`, `setScope(scope)`, `clearQuery()` (empties the field, keeps the scope), `retry()` (sends the last
  request again).
- `openHit(hit)` emits `OpenChat(chat, MessageRef(chat, id))`; `openChat(chat)` emits `OpenChat(chat, null)`.
- `openContact(contact)` calls `SearchRepository.ensureChat(contact.id, contact.name)` (item 15's `EnsureChat` is
  `INSERT OR IGNORE`, so it does nothing when the chat exists), then emits `OpenChat(contact.id, null)` at once;
  nothing is sent to the contact, and the chat joins the chat list only once it has a message (AC-12).
- `onCleared` calls `SearchRepository.clear()`, so a late answer is dropped.
- `toString` of `SearchUi` and `SearchRowsUi` prints counts, the scope and flags only (AC-23).

#### The search screen (`chats/search/SearchScreen.kt`, `SearchRows.kt`)

- **The header** (DESIGN ChatsSearch): `surfaceContainerHigh` with a bottom radius of 28, `sharedSearch()` on it.
  Its first row is a 48 dp back `ZapIconButton` (`ArrowBack`, spoken "Close search") and
  `ZapSearchField(container = false)` (clear spoken "Clear search"), with no inner pill, as the mock draws it. Under
  it a row of `FilterChip`s All, Photos (`Image`), Links (`Link`), Docs (`Description`), the selected one with a
  `Check` in place of its icon, spoken "Photos, selected" / "Photos, not selected".
- **Focus:** the field is focused and the keyboard shown the first time the screen is composed, through a
  `FocusRequester` in a `LaunchedEffect` guarded by `rememberSaveable { focusedOnce }`, so a return from a chat (the
  entry composed again) does not open the keyboard.
- `ZapWavyProgress(null)` under the header while `searching`, 4 dp high.
- **Before typing** (blank field, All): the hint "Search chats, contacts and messages" in `bodyLarge`
  `onSurfaceVariant`, centred, 48 dp under the header (the mock's place).
- **The list:** under All, Links and Docs, one `LazyColumn` with a `rememberSaveable` `LazyListState`, so Back from a
  chat returns to the same scroll (the entry keeps its saveable state, spec question 4). Under All the sections,
  each with a `SectionHeader` (`titleSmall` `primary`, a heading for TalkBack) are "Chats", "Contacts" and
  "Messages"; under Links and Docs the hits are drawn with no header.
  1. chat rows: `ChatRow(row, formats, nameMatch = range, archivedLabel = archived, avatarKey = null)`, so no avatar
     flies between Chats and the search screen; a tap only (question E-2) calls `openChat`;
  2. contact rows (`ContactRowView`): a 40 dp `ShapeAvatar`, the name with its match bold `primary`, and
     `SearchRepository.number(id)` under it in `onSurfaceVariant`; one node spoken "{name}, contact, start a chat";
  3. hit rows (`HitRowView`, 76 dp): a 40 dp `ShapeAvatar` of the chat (no shared key), the chat's name (with
     "Archived" in `labelMedium` `onSurfaceVariant` after it when archived) and the time in the chat list's time
     words, and `SnippetText` under them; a 48 dp `BlurredPreview` with radius 8 at the end where the hit is a
     photo, video or document with a thumbnail. A tap calls `openHit`.
- **`SnippetText`:** two lines, ellipsised. The text is the snippet's prefix ("You: ", "{member}: "), then for a
  photo, video or GIF hit `kindWord(kind)` and " · " (`search_kind_photo` "Photo", `_video` "Video", `_gif` "GIF",
  this module's own words; other kinds have no word, since their snippet is already their caption, file name or
  label), then the message drawn with `parseMarkup` and `markupText`. The match ranges are taken again over the
  drawn text, because the markup marks are gone from it: `MessageMatch.ranges(drawn, query)`, shifted by what
  comes before, bold `primary` (`SpanStyle(fontWeight = Bold, color = primary)`). With `onTextLayout`, when the
  first match starts after the end of line 1, the text is drawn again from `leadIn(snippet, match)` with "…" in
  front (spec "Expanded search", item 3; AC-3).
- **Under Photos:** in place of the `LazyColumn`, one `LazyVerticalGrid(GridCells.Fixed(3))` with 4 dp gaps and a
  `rememberSaveable` `LazyGridState`, its tiles `MediaTile` with `mediaTileShape(index, count)`, each opening the
  chat at that message, spoken "{Photo/Video/GIF} from {chat}, {time}"; the footer is its last item with
  `GridItemSpan(maxLineSpan)`. A video's `durationText` is the conversation's duration form (`m:ss`).
- **The footer**, as the last item: "More results: refine your search" when the answer was truncated and the query
  is not blank; "Showing the newest 50 photos" ("… links", "… documents") when it was truncated and the field is
  blank under that scope; `bodyMedium` `onSurfaceVariant`, centred.
- **Empty and failed:** `EmptyState(icon = Search, title = the spec's words, body = "")`; failed uses `Error`,
  "Couldn't search. Try again." and the action "Try again" calling `retry()`.
- **Back:** the system back or the header's back pops `SearchKey`; Chats shows as it was (its own list state is
  kept by its entry), with the bar's text empty because the search screen's state goes with its entry.
- **The keyboard** hides on the list's first drag (a `NestedScrollConnection` whose `onPreScroll` calls
  `keyboard.hide()` once per drag and consumes nothing).

#### The Archived screen's search

- `ArchivedScreen` (item 17's) gets a 48 dp `Search` action in `ZapSubScreenBar`, spoken "Search"
  (`archived_search` in `feature/chats`), calling `onOpenSearch`: the same search screen, over Archived, so Back
  returns to Archived. Item 17 merges first (the branch rule above), so this part adds the action to item 17's
  screen.

#### In-chat search (`ConversationViewModel.kt`, `ChatSearchBar.kt`, `ConversationScreen.kt`)

- **The overflow** on `TopBar`: `MoreVert` at the end, spoken "More options", opening `ZapMenu` with "Search"
  (`Search` icon) and "Starred messages" (`Star` icon, `onOpenStarred`). The selection bar already replaces the top
  bar while selecting.
- **State:** `InChatSearchUi(query: String, day: LocalDate?, search: InChatSearch?, currentId: String?, dayPicker:
  Boolean)` in `ConversationUiState.search`, null when not searching, held in the view model (AC-21; it outlives
  rotation, and after the process is killed the shell starts on Chats).
- **Sending:** text after the pause, from the first character; a day change (picked or removed) sends at once,
  with the text as it stands. The view model calls `searchChat(chat, query, day?.let { DayRange.of(it, zone) })`
  and builds part 1's `InChatSearch` from `chatResults`; a blank query with no day calls `clearChat()` and sends
  nothing.
- **Moving:** `older()` and `newer()` take part 1's `InChatSearch.older()` / `newer()`, set `jumpSource =
  JumpSource.Search` and call `repository.jumpTo(MessageRef(chat, hit.id))`. A new answer starts at the newest hit
  and jumps to it in the same way.
- **The capped notice:** when `capNoticeShown` turns true, the snackbar "Only the newest 80 matches", once.
- **The bar** (`ChatSearchBar`), in place of `TopBar` with the cross-fade the selection bar uses, as the mock draws
  it: a 48 dp back `ZapIconButton` (spoken "Close search") outside the field, `ZapSearchField(container = true)`
  (placeholder "Search", clear spoken "Clear search"), then a 48 dp `ZapIconButton` with `CalendarMonth`, spoken
  "Search by date". Under them, when a day is picked, an `InputChip` with `ConvFormats.shortDay(day)` ("Nov 12") and
  a trailing `Close`, spoken "Nov 12, remove date". The pinned banner is part of `TopBar` and is hidden while
  searching.
- **The date picker** (`ZapDatePicker(initial: LocalDate, today: LocalDate, onPick: (LocalDate) -> Unit,
  onDismiss)`): M3's `DatePickerDialog` with a `DatePicker` and the buttons "Cancel" and "OK" (`ds_cancel`,
  `ds_ok` in `core:designsystem`). `today` is `LocalDate.now(zone)` from the view model's `ZoneProvider`. The
  picker's millis are UTC midnights: `initialSelectedDateMillis = initial.atStartOfDay(ZoneOffset.UTC)
  .toInstant().toEpochMilli()`, the pick read back with `Instant.ofEpochMilli(it).atZone(ZoneOffset.UTC)
  .toLocalDate()`, and `selectableDates` allows a UTC date that is not after `today`. It opens on the picked day,
  else today; OK sets `day`, Cancel changes nothing.
- **The toolbar:** `ZapSelectionToolbar` in the composer's place, with `toolbarRoom` as selection uses, its label
  first and then two items, as the mock orders them: up (`KeyboardArrowUp`, "Previous match", `enabled = canOlder`)
  and down (`KeyboardArrowDown`, "Next match", `filled = true`, `enabled = canNewer`) (DESIGN ChatSearch). The
  label is "4 of 5" (spoken "Hit 4 of 5"), "80 of 80+" (spoken "Hit 80 of more than 80"), "No results", "No
  messages on Nov 12" or "Couldn't search". With a blank query and no day the toolbar is not shown. While
  searching, the composer and the jump-to-newest button are hidden and a long press on a bubble does nothing, so
  the search and selection toolbars never meet (question E-1).
- **Closing:** back (system or the bar's) calls `clearChat()` and sets `search = null`; the top bar and the composer
  come back, the highlights go, the list stays where it is (AC-16). Opening the overflow's Search again starts empty.

#### Highlights (`BubbleContent.kt`, `MarkupText.kt`, `MatchRing.kt`)

- `MessageList` gives each bubble `find = BubbleFind(query, current = id == currentId)` while `search != null`, and
  null otherwise.
- `MarkupBody` builds the drawn text from the spans (a caption for media), then `marks = remember(drawn.text, query)
  { if (query.isBlank()) emptyList() else MessageMatch.ranges(drawn.text, query) }`. The ranges are worked out here,
  not in the view model, because only the screen has the drawn text. It passes `marks` and, for the current hit,
  `current = marks.firstOrNull()` to `markupText`, keeps the `TextLayoutResult` from `onTextLayout`, and draws
  `Modifier.matchRing(layout, current)` on the `Text`.
- The current hit's bubble gets `ring = true` on `MessageBubble` when it has no range in its drawn text (a contact
  card's name, a place), and with a day and a blank query; then nothing is marked.
- **TalkBack:** the current bubble's description starts with `conv_search_match_spoken` "Match, %1$s, match. " and
  the words under `current`, or "Match. " for a ringed bubble; other bubbles are read as before.

#### Opening at a target (`ConversationViewModel.kt`, `ConversationScreen.kt`)

- With `at`, `init` calls part 1's `repository.openAt(chat, at)` instead of `open`, sets `openAt =
  OpenAt.Message(at.id)` and `jumpSource = JumpSource.Target`. `onCleared` still calls `close`. `onWindow`'s paging
  of older pages while unread is above 0 is skipped while `openAt is OpenAt.Message`, so it does not page away from
  the target.
- The opening effect, for `OpenAt.Message`, sets `opened = true` and does not scroll; the jump places the list.
- `JumpSource` is `Quote` (a quote tap, the pinned banner, a reply from the viewer: today's jumps, which set it),
  `Target` (`at`, a pending jump, a Starred tap) and `Search` (in-chat moves). It is on `ConversationUiState`.
- The jump effect: `centre(index, smooth = !reduce && opened && jumpSource != Target)`, so a chat opened at a
  target does not animate up from the newest message; `pointedOut` is set unless `jumpSource == Search` (the ring is
  the mark there).
- `Missing` shows "This message isn't available anymore" over the newest messages, for every source. `Failed`
  shows "Couldn't open this message. Try again." for `Target` and `Search` (owner, part 1 question 2; spec
  revision 2026-12-25), and item 11's "Couldn't load older messages. Try again." for `Quote`.
- The route collects `pendingJump`; for a ref of its own chat, while it is on top, it sets `jumpSource = Target`,
  calls `jumpTo(ref)`, then `onJumpTaken()`.

#### The Starred screens' view model (`conv/starred/StarredViewModel.kt`)

`@HiltViewModel` with `@AssistedInject` `Factory.create(chat: String?)`, over `StarredRepository`, `ChatRepository`
(chat names), `ConversationRepository` (`contacts`, `ownIds`, for `Names` as `ConversationViewModel` builds it, with
`conv_you` and `conv_unknown`), `ZoneProvider` and `Clock`. State lives in the view model (it outlives rotation).

- `init` calls `load()` only when `StarredRepository.state` is not already `Loaded`, so a cached list shows with no
  spinner, and `Idle` draws like `Loading`.
- **State:** `StarredUi(chat: ChatId?, chatName: String?, query: String, searchOpen: Boolean, list: StarredList,
  state: StarredState, offline: Boolean, cards: List<StarredCard>)`, with `StarredCard(ref, sender: String, chatName:
  String?, timeLabel: TimeLabel?, bubble: ConvItem.Bubble, spoken: String)`, built for the shown items of part 1's
  `StarredList` with `singleBubble(message, names, zone, starred = true)`. Filtering is part 1's `StarredList` and
  runs on each key, with no pause (the cards are in memory).
- **Unstar:** `unstar(ref)` adds it to `pending` and emits `StarredEffect.ShowUndo(ref)`. The screen first dismisses
  any snackbar showing (its `Dismissed` result sends that one), then shows "Unstarred" with "Undo"
  (`SnackbarDuration.Short`) and reports the result: `ActionPerformed` calls `undo(ref)`, which removes it from
  `pending` and sends nothing; `Dismissed` calls `send(ref)`, which calls `StarredRepository.unstar(ref)`, and its
  `Failed` result emits `ShowFailed` ("Couldn't unstar. Try again.", AC-19).
- **Rotation:** the snackbar's coroutine is cancelled with the old screen, so no result comes. The new screen
  collects `StarredUi.undo: MessageRef?` (the newest pending ref) and shows its snackbar again; the effects flow is
  only for new unstars.
- **Leaving:** `onCleared` calls `sendDue()`, which sends every `due()` ref, so an unstar is sent when the owner
  leaves (spec). The view model is cleared when its entry leaves the back stack, not on rotation
  (`rememberViewModelStoreNavEntryDecorator`). `unstar` is not a suspend call and its work runs in the application
  scope, so it finishes after the screen is gone. A killed process sends nothing, as the spec says.
- `offline` from `StarredRepository.offline`.
- `open(card)` calls the route's `onOpen(card.ref)`; the shell's `open(chat, at)` handles both screens.
- `toString` of `StarredUi` and `StarredCard` prints counts and flags only (AC-23).

#### The Starred screens (`conv/starred/StarredScreen.kt`)

- **The bar:** `ZapSubScreenBar` (item 17's) with back, "Starred", the chat's name as subtitle on a chat's screen,
  and a 48 dp `Search` action, spoken "Search starred messages". The action swaps the bar for a 48 dp back button
  and `ZapSearchField(container = true)` (placeholder "Search starred messages", clear spoken "Clear search"), as
  in-chat search draws it; that back closes the search and clears the query.
- **The cards** (DESIGN Starred), in a `LazyColumn`, 16 dp apart, 16 dp side margins: radius 24,
  `surfaceContainerLowest`, a 1 dp `outlineVariant` border, 12 dp inside. The header row: a 24 dp `ShapeAvatar` of
  the sender, the sender in `labelLarge` `onSurface`, then " › {chat}" in `labelLarge` `onSurfaceVariant` on a
  group's card or a direct chat's sent message (part 1's words, "You" on either side), and the date at the end in
  the chat list's time words, `labelMedium` `onSurfaceVariant`. Under it, `ConvBubble(card.bubble, …, inert =
  true)` straight on the card, with no doodle background, as the mock draws it, the star in its meta row. A voice
  note's play button does nothing (`inert`).
- **A tap** on a card is `open(card)`. **A long press** opens `ZapMenu` with "Unstar" (`Star` icon; while offline
  `enabled = false` with the supporting line "You're offline"). TalkBack: the card is one node, `card.spoken`
  ("Starred message from {sender}, {date}, {text or preview words}"), with a custom action "Unstar" while online.
- **States:** `Loading` and `Idle` show `ZapWavyCircularProgress(null)` centred. `Failed` shows `EmptyState(Error,
  "Couldn't load starred messages. Try again.", "", "Try again")` calling `load()`. An empty list shows
  `EmptyState(Star, "No starred messages" (a chat's: "No starred messages in this chat"), "Tap Star on a message and
  it shows up here.")`; the second line is item 11's (spec 022), as the spec says item 11 changes it. No match
  shows `EmptyState(Search, "No starred messages match “{query}”", "")`.
- The snackbar host sits at the bottom with the navigation bar inset.

#### Strings

All new; each module has its own.

- **`feature/chats`:** `search_placeholder` "Search chats and messages"; `search_hint` "Search chats, contacts and
  messages"; `search_scope_all` "All", `search_scope_photos` "Photos", `search_scope_links` "Links",
  `search_scope_docs` "Docs"; `scope_selected` "%1$s, selected", `scope_not_selected` "%1$s, not selected";
  `search_section_chats` "Chats", `search_section_contacts` "Contacts", `search_section_messages` "Messages";
  `search_archived` "Archived"; `search_kind_photo` "Photo", `search_kind_video` "Video", `search_kind_gif` "GIF";
  `search_more` "More results: refine your search"; `search_newest_photos` "Showing the newest 50 photos",
  `search_newest_links` "Showing the newest 50 links", `search_newest_documents` "Showing the newest 50 documents";
  `search_no_results` "No results for “%1$s”"; `search_no_photos_query` "No photos for “%1$s”",
  `search_no_links_query` "No links for “%1$s”", `search_no_documents_query` "No documents for “%1$s”";
  `search_no_photos` "No photos", `search_no_links` "No links", `search_no_documents` "No documents";
  `search_failed` "Couldn't search. Try again."; `search_retry` "Try again"; `search_close` "Close search";
  `search_clear` "Clear search"; `search_contact_spoken` "%1$s, contact, start a chat"; `search_tile_spoken` "%1$s
  from %2$s, %3$s"; `search_you` "You"; `search_unknown` "Unknown"; `chats_more` "More options"; `chats_starred`
  "Starred messages"; `archived_search` "Search".
- **`feature/conversation`:** `conv_search` "Search", `conv_starred_messages` "Starred messages",
  `conv_search_date` "Search by date", `conv_search_day_remove` "%1$s, remove date", `conv_search_count` "%1$d of
  %2$d", `conv_search_count_plus` "%1$d of %2$d+", `conv_search_count_spoken` "Hit %1$d of %2$d",
  `conv_search_count_plus_spoken` "Hit %1$d of more than %2$d", `conv_search_none` "No results",
  `conv_search_no_day` "No messages on %1$s", `conv_search_failed` "Couldn't search", `conv_search_previous`
  "Previous match", `conv_search_next` "Next match", `conv_search_capped` "Only the newest 80 matches",
  `conv_search_match_spoken` "Match, %1$s, match. ", `conv_search_match_whole` "Match. ", `conv_search_clear` "Clear
  search", `conv_open_failed` "Couldn't open this message. Try again."; for Starred: `starred_search` "Search
  starred messages", `starred_empty` "No starred messages", `starred_empty_chat` "No starred messages in this
  chat", `starred_empty_line` "Tap Star on a message and it shows up here.", `starred_no_match` "No starred
  messages match “%1$s”", `starred_failed` "Couldn't load starred messages. Try again.", `starred_retry` "Try
  again", `starred_unstarred` "Unstarred", `starred_undo` "Undo", `starred_card_spoken` "Starred message from %1$s,
  %2$s, %3$s", `starred_to` "› %1$s".
- **Reused in `feature/conversation`, not added:** `conv_more` "More options", `conv_starred` "Starred" (the Starred
  bar's title), `conv_unstar` "Unstar" (menu item and custom action), `conv_unstar_failed`, `conv_away` "You're
  offline", `fwd_search_close` "Close search".
- **`core:designsystem`:** `ds_cancel` "Cancel" and `ds_ok` "OK", unless they exist there.

#### Order of work

On `feature/search-screens`, each step leaving the build green:

1. **Design system:** `ZapLargeTitleBar`'s `actions`, `ZapScrollAway`, `ZapSearchBar` and `ZapSearchField`,
   `ZapMenu` and `MenuItem`'s two fields, `ZapDatePicker`, the toolbar's label and
   `enabled`, `markupText`'s marks, `matchRing`, `MessageBubble.ring`, `MediaGrid`, `EmptyState`'s blank body,
   `sharedSearch`, `fade`, `TimeLabel`'s move; their tests and screenshots.
2. **Data:** `SearchRepository`'s `known`, `ensureChat` and `number`, with the fake and tests.
3. **The shell and opening at a target:** the keys, `open(chat, at)`, `pendingJump`, `openSearch`, `openStarred`,
   the slot holders with the routes' parameters (`SearchRoute` and `StarredRoute` as empty stubs, filled in steps 4
   and 6); `ConversationViewModel`'s `at`, `OpenAt.Message`, `JumpSource`, the jump effect, the route's
   `pendingJump`; `MainShellTest`, `ChatsReturnTest`, `ConversationViewModelTest`, `SamplePages.kt`.
4. **The search screen:** `SearchViewModel`, `SearchScreen`, `SearchRows`, the Chats bar and overflow, Archived's
   action; their tests and screenshots; the Chats images recorded again.
5. **In-chat search:** the overflow, `ChatSearchBar`, the toolbar, the highlights; their tests and screenshots; the
   conversation images recorded again.
6. **The Starred screens:** `singleBubble`, `StarredViewModel`, `StarredScreen`; their tests and screenshots.
7. **Hands-on** on the owner's phone in "You" and the contact chat named for items 13 to 15, the TalkBack and 200 %
   pass, the log check and the speed measure, written in build.md; DESIGN, the system reviews, `CLAUDE.md`'s test
   and image counts.

#### Risks, part 2

- **The search screen as its own entry** departs from DESIGN's "ChatsKey (search expanded)" (question P2-1; the
  reason is under "Rejected alternatives, part 2").
- **Highlights over markup:** ranges are worked out over the drawn text, so a match across a formatting mark
  (`*par*king`) is found in the drawn "parking" but not by the core in the stored text, and the reverse. The core's
  hits decide which bubbles are hits; the marks are only drawn where the drawn text matches. `BubbleFindTest
  .acrossAMarkIsMarked` and `.coreHitWithoutDrawnMatchIsRinged` pin both.
- **Many highlights in a long chat:** `MessageMatch.ranges` runs per bubble when it is composed; it is linear in the
  text and remembered per text and query.
- **Two toolbars and the snackbar:** selection is off while searching (question E-1), so only one toolbar shows; the
  snackbar already rises by `toolbarRoom`.
- **Unstar on leaving:** it depends on `onCleared` running when the entry leaves and not on rotation; a test rotates
  with a pending unstar and checks nothing is sent and the snackbar shows again, and another pops the entry and
  checks it is sent.
- **The scroll-away layer and pull to reconnect:** the pull indicator is drawn under the layer; it is checked in
  `ChatsScrollTest.pullStillShows`.
- **Item 17's pieces:** `ArchivedKey`, `ZapSubScreenBar`, `ZapFilterRow`, `ChatsHooks` and `ArchivedExits` come from
  item 17's part 2 (merged, PR 144). If item 17's build changes them, this part follows them.

#### Existing tests and images that change

- **Edited:** `MainShellTest` and `ChatsReturnTest` (the slot holders), `ChatsScreenTest` and `ChatsScreenshotTest`
  (the overflow and the search bar), `ZapLargeTitleBarTest` and `ZapLargeTitleBarScrollTest` (the `actions` row),
  `SelectionComponentsTest` (label and `enabled`), `RowDescriptionTest` and `ChatRowsTest` (the new defaults
  change nothing; one case each for the new inputs), `ConversationScreenshotTest`, `PartTwoScreenshotTest`,
  `MediaScreenshotTest` and `RaisedContrastScreenshots` (the overflow button on `TopBar`), `TimeLabelTest` (moved).
- **Images recorded again:** every Chats image (the overflow, the search bar) and every conversation image with
  `TopBar` (the overflow), compared by eye with docs/design/screens/ before they are committed; `CLAUDE.md`'s counts
  change.
- **Unchanged:** `ConversationViewModelTest`, `ConversationRouteTest`, `MessageActionsViewModelTest` and
  `ColourChangeTest` build the view model directly and keep compiling through `at`'s default;
  `MessageInfoViewModelTest`.

#### Proof, part 2

| Criterion | Shown by |
|---|---|
| AC-1 | `ChatsScreenshotTest.searchBar` (dark, light, 200 %, right to left) against DESIGN Chats; `ZapSearchBarScreenshotTest`; `ChatsScrollTest`: the bar leaves after the title collapses, returns on any scroll down, the title only at the top (question P2-2) |
| AC-2 | `MainShellTest`: `openSearch` over Chats and over Archived, Back to each; `SearchScreenTest.opensFocusedWithAllSelected`, `noKeyboardAfterReturn` |
| AC-3 | `SearchViewModelTest.sectionsInOrder`; `SearchRowsTest.snippetLeadIn`, `snippetPrefixes`, `kindWords`; `SearchScreenshotTest` against DESIGN ChatsSearch (dark, light, right to left, 200 %) |
| AC-4 | `SearchViewModelTest.oneCharacterSendsNothingUnderAll`, `oneCharacterUnderAScopeSendsBlank`, `aShorterQueryClears`; `SearchResultsTest.oneCharacterUnderAllNeedsNoAnswer` |
| AC-5 | part 1's (`MessageMatchTest`) |
| AC-6 | `SearchViewModelTest.scopeSendsAtOnce`; `SearchScreenshotTest.photosGrid`; `MediaGridScreenshotTest` (corners, video, starred) |
| AC-7, AC-8 | `SearchScreenTest`: the footers, the empty words for each scope, failed with Try again sending again |
| AC-9 | `SearchScreenTest.archivedLabel`; `RowDescriptionTest.archived`; the data side is part 1's |
| AC-10 | `MainShellTest.hitOpensOverSearchAndBackReturns`, `openAtTheOpenChatJumps`, `viewerTakesAChatOpenedAtATarget`; `SearchScreenTest.scrollKeptAfterBack`; `ConversationViewModelTest.openAtCallsOpenAt`, `openAtSkipsUnreadPaging` |
| AC-11 | `ConversationViewModelTest.missingTarget`, `failedTargetSaysCouldNotOpen`, `quoteJumpKeepsItsWords`; `ConversationScreenTest.targetDoesNotAnimate` |
| AC-12 | `SearchViewModelTest.contactRowEnsuresAChatAndSendsNothing` |
| AC-13 | `ConversationViewModelTest.inChatSearchSendsFromOneCharacter`, `olderAndNewerJump`; `ConversationScreenTest.toolbarEnds`, `searchMovesHaveNoHighlight`, `longPressOffWhileSearching`; `MarkupTextTest.marks`; `BubbleFindTest` (both markup cases, the spoken words); `ChatSearchScreenshotTest` against DESIGN ChatSearch (dark, light, right to left, 200 %) |
| AC-14 | `ConversationViewModelTest.cappedNoticeOnce` |
| AC-15 | `ConversationViewModelTest.dayWithAndWithoutText`, `daySendsAtOnce`; `ConversationScreenTest.datePickerSetsTheChip`, `chipRemovesTheDay`; `ZapDatePickerTest.noFutureDays`, `dayRoundTripsInAnyZone` |
| AC-16 | `ConversationScreenTest.closingRestoresBarAndComposer`; part 1's `InChatSearchTest.newMessagesAreNotCounted` |
| AC-17 | `MainShellTest`: Starred from Chats and from a chat, a tap from each (question P2-3); `StarredViewModelTest.filters`; `StarredScreenshotTest` against DESIGN Starred (dark, light, right to left, 200 %) |
| AC-18 | `StarredViewModelTest.changesFromThePhone` on `FakeStarredRepository` |
| AC-19 | `StarredViewModelTest`: undo sends nothing, dismissed sends, a second unstar sends the first, leaving sends, rotation sends nothing and shows the snackbar again, offline disables, failed says so |
| AC-20 | `StarredScreenshotTest.empty`, `emptyChat`, `failed` (the second line is item 11's, as the spec allows); `StarredViewModelTest.retry`, `cachedListShowsNoSpinner` |
| AC-21 | `SearchRotationTest`, `ChatSearchRotationTest` and `StarredRotationTest` (Robolectric, a test activity hosting the route over fake-backed view models, `ActivityScenario.recreate()`): query, scope, day, current hit and the list scroll kept |
| AC-22 | Hands-on checklist row: TalkBack and 200 % on the three screens; the 200 % variants of `ChatsScreenshotTest`, `SearchScreenshotTest`, `ChatSearchScreenshotTest` and `StarredScreenshotTest` show nothing clipped |
| AC-23 | `SearchUiLoggingTest` in `feature:chats` (`SearchUi`, `SearchRowsUi`) and `StarredUiLoggingTest` in `feature:conversation` (`InChatSearchUi`, `StarredUi`, `StarredCard`); hands-on log check |
| AC-24 | Hands-on: the time from the pause to results on the owner's archive, in build.md |

Commands: module first (`:core:designsystem`, `:core:data`, `:feature:chats`, `:feature:conversation`, `:app`:
compile, detekt, unit tests, `verifyRoborazziDebug`), then `spotlessCheck detekt lint test verifyRoborazziDebug`,
then the hands-on runs. Screenshots are recorded with `recordRoborazziDebug` and compared by eye with
docs/design/screens/ before they are committed.

#### Rejected alternatives, part 2

- **M3E's expanded `SearchBar` (`ExpandedFullScreenSearchBar`) for the search screen:** it draws in its own window
  over everything, so a chat opened from a hit would open under it, and Back from the chat could not return to the
  search as it was. Its own entry keeps the results and the scroll in the back stack (question P2-1).
- **M3E `AppBarWithSearch` on Chats:** it replaces the title bar, so the large "Chats" title and its status
  subtitle from step 3b would go (DESIGN §15 row 23 leaves the choice to this item). It stays a candidate for
  item 21.
- **A `below` slot inside `ZapLargeTitleBar` for the search bar:** the bar's one exit-until-collapsed behaviour
  only grows back at the top, so the search bar could not come back on any scroll down (question P2-2).
- **A second copy of a chat over its own Starred screen:** two conversations of one chat would hold two windows of
  it, and the shell keeps one conversation (question P2-3).
- **Working out highlight ranges in the view model:** only the screen has the drawn text, after markup.
- **`SavedStateHandle` for the screens' state:** the view models outlive rotation, and after the process is killed
  the shell starts on Chats, so it would restore nothing.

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
  a shared-element animation, is drawn to match the mock (checked by `SearchScreenshotTest`), and keeps its results and scroll under an opened chat;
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

From part 2's EGM review (2026-12-25):

- **E-1. In-chat search and the rest of the conversation.** The spec does not say what a long press or the
  jump-to-newest button does while in-chat search is open. Recommendation: while searching, a long press on a bubble
  does nothing and the jump-to-newest button is hidden, with the composer, so the search toolbar and the selection
  toolbar never show together; closing search brings both back.
  **Answer (owner, 2026-12-25):** yes (the owner told us to go ahead on every recommendation).
- **E-2. Chat rows in search results.** After item 17, a chat row in the list can be long pressed to select, swiped
  and given TalkBack actions such as Pin and Archive. Recommendation: in search results a chat row only opens the
  chat on a tap, and shows the last message as it was when the search ran, with no typing or draft line, so the
  results never move while they are open.
  **Answer (owner, 2026-12-25):** yes (the owner told us to go ahead on every recommendation).

## Decided while building

- 2026-12-25, at merge (autonomous rule, owner 2026-12-25): item 17's part 2 merged first with `ChatsHooks`,
  `ArchivedExits` and a fixed filter row. Part 2 adds its fields to those holders instead of a new `ChatsSlot`, keeps
  the filter row fixed under the search bar (it moves up only as far as the title bar), and hides the search bar
  while selecting.

- 2026-12-24, before building (change 022's plan, "Going to a message"): item 11 is built first and brings `jumpTo`,
  `clearJump`, `Jump`, `LoadUntil`, `HistoryUnavailable`, `SetStar`, `StarChanged` and `StarEvent`. It corrects "Opening a chat at a
  message", rule 5: an older page without the target may answer an earlier request, so the jump stays `Loading`; only
  `Unavailable` or the 10 s end it.
