# Plan: contacts, new chat and contact info

**Status:** Draft
**Triage:** [TR-063](../../triage.md) · **Spec:** [spec.md](spec.md) · **Branch:** `feature/contacts-data` from
`main`; part 2 on `feature/contacts-screens` (see "Two parts")
**EGM review:** not run

<!-- Status becomes: Agreed (engineer, YYYY-MM-DD) | Building | Built | Merged (PR n) | Dropped: reason.
     EGM review becomes the result line written by the egm-gate skill, or: skipped (role, YYYY-MM-DD): reason.
     It must be one of those two before the status is Agreed.
     No file changes before Agreed. Ready when someone else could build from this alone, without making a choice. -->

## Detailed Implementation Plan

### Two parts

Like items 13 to 18 ([PR 58](https://github.com/Mrunal-Shah7/whatsapp-expressive/pull/58) to
[PR 76](https://github.com/Mrunal-Shah7/whatsapp-expressive/pull/76)), this plan holds only what the UI overhaul does
not touch. The screens wait for step 3a (the conversation's top bar, where the header tap goes) and step 3b (the
chat list, where the new-chat button sits, and the shared transitions).

- **Part 1, this plan:** the fork pull request (About and the save result), the bridge's new commands, events and
  exported functions, the model types, the bridge flows, and the repositories and plain functions behind every
  slice: photos (A), the contact list, numbers, the number check and saving (B), About, blocking and groups in common
  (C), and the chat's media, links and docs (D). Nothing on screen changes, and nothing the owner can reach sends a
  new command.
- **Part 2, outline below, detailed after steps 3a and 3b merge:** the screens, view models, strings, navigation and
  hands-on runs. It goes back to the owner for agreement before it is built.
- **When building starts:** after the UI overhaul is done and items 15 and 17 have merged (this plan uses their
  pieces), in the owner's own Claude Code session; nothing is built in this environment (owner, 2026-12-22).

### What part 1 needs from items 15, 16, 17 and 18

They are built and merged before this item, so this plan adds none of their pieces. If one of them is not merged
when building starts, the builder stops and asks the owner.

- **Item 15** ([plan 030](../030-share-and-links/plan.md), agreed): `FfiCommand::CheckNumber`, `FfiCommand::EnsureChat`,
  `CoreBridge.numberChecks` (`NumberCheckEvent`), `CoreBridge.known` (`KnownChat`, every chat but channels and
  Status, with `archived`, `locked` and `left`), `model/ChatSearch.kt` (`matches`), `model/Initials.kt`, and the
  invite sheet's `InviteRepository` and `LinkParser.inviteCode` for Join via invite link.
- **Item 16** ([plan 031](../031-message-notifications/plan.md), agreed): adds `unread` and `mutedUntilMs` to
  `KnownChat`. This plan adds two more fields beside them (see "Bridge contract"); the two changes do not touch the
  same lines.
- **Item 17** ([plan 032](../032-chat-list-actions/plan.md), agreed): `ChatActionRepository` (`mute`, `clear`,
  `delete`, `outcomes`), which contact info's Notifications, Clear chat and Delete chat call; `ChatRepository.chat(id)`
  for a chat that is listed or archived.
- **Item 18** ([plan 033](../033-search-and-starred/plan.md), agreed): `ChatSearch.range`, the highlight New chat's
  matches reuse.

### Fork requirements

One fork pull request on `Mrunal-Shah7/zapfast`, branch `android-core`, made by the owner from their computer
(CLAUDE.md: changes to the core go in the fork's clone, `~/src/zapfast-fork`, by pull request inside the fork;
"Bundle core changes": this is the item's only fork change). This repository then moves its submodule pointer once,
in the bridge pull request. Items 18 and 20 each have a fork pull request of their own; when two are built close
together, the owner may move the pointer once for both, and says so under "Decided while building". Paths are in
`core/zapfast/src/` at `f3e6f0b`; `worker.rs` is `backend/worker.rs` and `worker/blocking.rs` is
`backend/worker/blocking.rs`.

The fork's checks are the ones its CI runs (`.github/workflows/ci.yml`), as plan 033 lists them.

1. **About.**
   - `backend.rs`, beside `FetchAvatar` (366): `Command::FetchAbout { id: String }` ("Asks WhatsApp for one person's
     About; answered by `Event::About`") and the internal `Command::AboutFetched { id: String, about: Option<String> }`.
   - `backend.rs`, beside `Avatar` (1440): `Event::About { id: String, about: Option<String> }` ("A person's About,
     or `None` when they have none, hide it, the request failed or there is no connection").
   - `worker.rs`, `handle_command`: `FetchAbout` finds `(self.connected_client(), Self::jid_of(&id))`; with either
     missing it emits `About { id, about: None }` at once. Otherwise it spawns
     `client.contacts().get_user_info(std::slice::from_ref(&jid))`, the request the worker already makes for the
     owner's own About (worker.rs 4485-4500), and reads `info.get(&jid).and_then(|info| info.status.clone())
     .filter(|about| !about.is_empty())`; an error gives `None` and logs `log::debug!("about not fetched")`, with no
     id and no error text (the text may carry the id). The task sends `AboutFetched`; its arm emits `About`.
   - Nothing is stored: `About` is not written to the archive or the contacts table.
2. **The save result.**
   - `backend.rs`, beside `ContactFailed` (1631): `Event::ContactSaveFinished { id: String, failure:
     Option<SaveFailure> }` and `pub enum SaveFailure { Offline, Refused }` (`Clone, Copy, Debug, PartialEq, Eq`).
   - `worker.rs` `save_contact` (7538): the branch with no client or no jid emits `ContactSaveFinished { id, failure:
     Some(Offline) }` after today's `Event::Error("Not connected to WhatsApp")`.
   - The `Command::ContactSaved` arm (8580-8608): with an error, `ContactSaveFinished { id, failure: Some(Refused) }`
     after today's `Event::Error("Could not save contact: …")`; on success, `ContactSaveFinished { id, failure: None }`
     after `Event::Contacts(vec![stored])`, so the new name is in the app before the answer. A generation mismatch
     still emits nothing.
3. **The desktop keeps its behaviour.** Its `Info` toast and `Error` toast for a save stay; `src/app.rs`'s event match
   (`handle_events`, 3717) gets one arm that ignores `About` and `ContactSaveFinished` if the match has no catch-all.
   Any other exhaustive match on `Command` or `Event` in the fork that the compiler names gets the same.
4. **Tests** (in `worker.rs`, beside the contact tests):
   - `fetch_about_without_a_connection_answers_none`;
   - `about_fetched_is_passed_on`: `AboutFetched { about: Some("Hi") }` gives `About` with it, and `None` gives `None`;
   - `save_contact_without_a_client_reports_offline`: `Error` then `ContactSaveFinished { failure: Some(Offline) }`;
   - `contact_saved_reports_its_result`: an error gives `Error` then `Refused`; success gives `Contacts`, `Info`,
     then `ContactSaveFinished { failure: None }`; an old generation gives nothing.

Nothing else in the core changes. The other commands and events this item uses exist at `f3e6f0b` (`backend.rs`):
`FetchBlocklist` (165), `SetBlocked { chat, blocked }` (166), `FetchAvatar { id, full }` (366), `ListChatShared {
chat, request }` (411), `SaveContact { id, full_name, first_name, to_phone }` (919), and the events `Blocklist {
state, error }` (1250), `ChatShared { request, result }` (1353), `ChatSharedChanged(ChatId)` (1360), `Contacts`
(1424) and `Avatar { id, full, path }` (1440).

What the core already does, which this plan relies on:
- **The block list is read on connect** (worker.rs 4415, `self.fetch_blocklist()` in `Connected`). A read while one
  is running or a change is on its way does nothing (`blocking.rs`, `fetch_blocklist`). One change at a time:
  `set_blocked` returns without an answer while one is pending (`blocklist.begin_change()`, worker/blocking.rs 69-96),
  so two Block taps send one request. A person who cannot be blocked (the owner, a group) is ignored with no answer
  (`blocking::eligible`); the app never asks for one.
- **Photos** (`fetch_avatar`, worker.rs 11305): a kept file under 24 hours old (`AVATAR_FRESH`, line 87) is the answer
  and nothing is asked; a zero-length file is "no photo" (`path: None`). An older file is sent at once, then WhatsApp
  is asked. While not connected, the request waits (`pending_avatars`) and nothing is sent until connected. A new
  photo is written to the same path.
- **Media, links and docs** (`load_chat_media`, worker.rs 11444; `ChatMedia::collect`, model.rs 717): each list holds
  the newest 500 (`MEDIA_LIST_LIMIT`, model.rs 690) with a `…_truncated` flag; links follow the rule spec "Links"
  gives.
- **Saving** (`save_contact`): the core writes the new name to its contacts and sends `Contacts` with it before its
  `Info`.

### Bridge contract (`rust/zapfast-ffi/src/`)

- **`api.rs`, commands** (each `Debug` arm prints the variant name and only the flags and request shown; never an
  id, name or number):
  - `FetchAvatar { id: String, full: bool }` → `Command::FetchAvatar { id, full }`; Debug `FetchAvatar(full)` or
    `FetchAvatar(small)`;
  - `FetchAbout { id: String }` → `Command::FetchAbout { id }`;
  - `SaveContact { id: String, full_name: String, first_name: Option<String>, to_phone: bool }` →
    `Command::SaveContact { .. }`; Debug `SaveContact(to_phone=…)`;
  - `FetchBlocklist` → `Command::FetchBlocklist`;
  - `SetBlocked { chat: String, blocked: bool }` → `Command::SetBlocked { chat, blocked }`; Debug `SetBlocked(true)`
    or `SetBlocked(false)`;
  - `ListChatShared { chat: String, request: u64 }` → `Command::ListChatShared { chat, request }`; Debug
    `ListChatShared(request)`.
- **`api.rs`, events**, each with an arm in `FfiEvent`'s hand-written `Debug`:
  - `Avatar { id: String, full: bool, path: Option<String> }` (`path` from the core's `PathBuf` with
    `to_string_lossy`). Debug: `full` and whether `path` is set.
  - `About { id: String, about: Option<String> }`. Debug: whether `about` is set.
  - `ContactSaveFinished { id: String, failure: Option<FfiSaveFailure> }` with `enum FfiSaveFailure { Offline,
    Refused }`. Debug: `failure`.
  - **`Blocked` grows:** `Blocked { ids: Vec<String>, known: bool, loading: bool, pending: bool, read_failed: bool,
    failure: Option<FfiBlockFailure> }` with `enum FfiBlockFailure { Offline, Refused }`. `ids` stays as today
    (sorted, empty while not known), so readers of the ids are unchanged. `known` is `state.ids.is_some()`; the
    rest are `Blocklist`'s fields (blocking.rs 41-48) and the event's `error`. Debug: the number of ids and the
    flags.
  - `ChatShared { request: u64, shared: FfiChatShared }` and `ChatSharedFailed { request: u64 }`, with
    `FfiChatShared { media: Vec<FfiMessage>, docs: Vec<FfiMessage>, links: Vec<FfiSharedLink>, media_more: bool,
    docs_more: bool, links_more: bool }` and `FfiSharedLink { message: String, timestamp_ms: i64, url: String, title:
    Option<String> }`. `media` and `docs` are the conversation's own message records (`messages::message`), so the
    app reuses their mappers and thumbnails. Debug: the request and the three counts and flags; `FfiSharedLink` is
    added to `redacted_debug!`.
  - `ChatSharedChanged { chat: String }`. Debug: the variant only.
- **`api.rs`, item 15's `FfiKnownChat` gains** `name: String` and `members: Vec<String>` (as `FfiChat`'s: a group's
  canonical member ids, empty otherwise), for groups in common across archived and locked groups (spec "Bridge",
  slice C). Its `Debug` adds the number of members, never the ids or the name.
- **`lib.rs`, exported functions** (`#[uniffi::export]`, added to the `pub use` list, as item 15's link parsers; they
  need no running core):
  - `international_phone(input: String) -> Option<String>` from `zapfast::util::international_phone` (util.rs 10):
    the digits when the input passes the core's rule, else `None`;
  - `editor_names(name: String, first: Option<String>) -> FfiEditorNames` from `zapfast::util::editor_names` (util.rs
    266), `FfiEditorNames { first: String, last: String }`, added to `redacted_debug!`.
- **`map.rs`, commands:** the six above. `exposed` adds `FetchAvatar`, `FetchAbout`, `SaveContact`, `FetchBlocklist`,
  `SetBlocked` and `ListChatShared`, and its doc list names change 036. `BlocklistFetched`, `BlockedSet`,
  `ContactSaved` and `AboutFetched` stay unexposed.
- **`map.rs`, events:**
  - `Event::Avatar` → `Avatar`; `Event::About` → `About`;
  - `Event::ContactSaveFinished` → `ContactSaveFinished`, `Offline` → `Offline`, `Refused` → `Refused`;
  - `Event::Blocklist { state, error }` → `Blocked` with `failure` from `error`; `BlocklistMapped` still adds `Blocked`
    from its state, with `failure: None`; `blocked()` takes `(&Blocklist, Option<Failure>)`;
  - `Event::ChatShared { request, result: Ok(media) }` → `ChatShared` when `shown(&media.chat)`, else nothing;
    `Err(_)` → `ChatSharedFailed { request }` (the text is not passed on; the app has its own words);
  - `Event::ChatSharedChanged(chat)` → `ChatSharedChanged` when `shown(&chat)`;
  - `Event::Error(text)` whose text starts with `"Could not save contact: "` → nothing: `ContactSaveFinished` says it
    (the app shows the core's general errors only on onboarding, `LinkViewModel`, so this is for the log's sake).
  - `Event::Info` stays not heard.
- **Tests (`tests.rs`):**
  - `contact_commands_are_exposed_and_map`: each new `FfiCommand` to its core variant, `exposed` true;
  - `avatar_about_and_save_events_map`, including `path: None` and both save failures;
  - `blocked_carries_the_list_state`: not known (empty ids, `known` false), known and empty, loading, pending, read
    failed, each failure; `BlocklistMapped` gives `Chats`, `KnownChats` and `Blocked` with `failure: None`;
  - `chat_shared_maps_and_hides_locked_chats`: three lists with their flags, a failure, a locked chat's answer and
    change dropped;
  - `known_chats_carry_names_and_members`;
  - `international_phone_is_the_cores` and `editor_names_are_the_cores`: the exported functions on the cases of the
    core's own tests in util.rs;
  - `the_core_answers_about_without_a_connection`: sends `FetchAbout` to a core with no client and maps its `About {
    about: None }`, as item 15's `the_core_reports_a_bad_number`;
  - `save_error_text_is_not_passed_on`;
  - `debug_hides_contact_fields`: every new command, event and record.

### The model types (`:core:model`)

`main/.../core/model/Contacts.kt`, new. Every `toString` hides ids, names, numbers, About texts, paths, URLs and
titles (PRD F-SEC-8):

```kotlin
data class AvatarAnswer(val id: String, val full: Boolean, val path: String?) // "AvatarAnswer(full=…, found=…)"
data class AvatarPhoto(val path: String, val version: Long) // version: the file's last-modified time
data class AboutAnswer(val id: String, val about: String?)
enum class SaveFailure { NotConnected, Refused }
data class ContactSaveAnswer(val id: String, val failure: SaveFailure?)
data class BlockList(
    val ids: Set<String>, val known: Boolean, val loading: Boolean, val pending: Boolean, val readFailed: Boolean,
) // toString: the count and the flags
enum class BlockFailure { NotConnected, Refused }
data class SharedLink(val message: String, val timeMs: Long, val url: String, val title: String?)
data class SharedLists(
    val media: List<ChatMessage>, val docs: List<ChatMessage>, val links: List<SharedLink>,
    val mediaMore: Boolean, val docsMore: Boolean, val linksMore: Boolean,
)
sealed interface SharedAnswer {
    data class Listed(val request: Long, val lists: SharedLists) : SharedAnswer
    data class Failed(val request: Long) : SharedAnswer
    data class Changed(val chat: ChatId) : SharedAnswer
}
data class EditorNames(val first: String, val last: String)
```

`main/.../core/model/CallingCodes.kt`, new:
- `ONBOARDING_CODES = listOf("91", "1", "44", "971", "61", "65", "49")`: onboarding's list in its order (change 007,
  `Country.kt`). Onboarding's `PhoneNumberTest` gains `assertEquals(ONBOARDING_CODES, COUNTRIES.dropLast(1).map {
  it.code })`, so the two cannot drift; onboarding itself is unchanged.
- `ALL_CODES: Set<String>`: every country calling code assigned in ITU-T E.164, copied once from the ITU's list with
  its date in a comment. Country codes are prefix-free, which `CallingCodesTest` checks (no code starts another).
- `fun ownCountryCode(ownNumber: String?): String?`: the longest of `ONBOARDING_CODES` that starts `ownNumber`, else
  null (spec "The owner's country").
- `fun splitCode(digits: String): Pair<String, String>?`: the one code in `ALL_CODES` that starts `digits`, and the
  rest; null when none does. New contact's paste (part 2) shows the code's country when it is in onboarding's list
  and "Other code…" with the code otherwise (spec "Country", AC-12).

`KnownChat` (item 15's `model/Links.kt`) gains `name: String = ""` and `members: List<String> = emptyList()`; the
defaults keep items 15 and 16's call sites and fixtures. Its `toString` adds the number of members only.

### Bridge flows (`CoreBridge`, `RealCoreBridge`)

- **`avatars: SharedFlow<AvatarAnswer>`**, **`abouts: SharedFlow<AboutAnswer>`**, **`contactSaves:
  SharedFlow<ContactSaveAnswer>`**, **`shared: SharedFlow<SharedAnswer>`**: not replayed, `extraBufferCapacity =
  CONVERSATION_BUFFER`, `SUSPEND`, emitted with `runBlocking { emit }` on the event thread as `conversation` is. Their
  repositories collect them from creation in the application scope.
- **`blocklist: StateFlow<BlockList>`**: `BlockList(emptySet(), known = false, …)` until the first `Blocked`, and
  again where `blocked` resets today (RealCoreBridge.kt 192, and on Unlinked or LoggedOut). **`blockFailures:
  SharedFlow<BlockFailure>`**: each `Blocked` with a `failure`, not replayed.
- **`blocked: StateFlow<Set<String>>` stays**, filled from the same event as today. `ComposerRepository.writable`,
  the composer and the chat list's "Draft:" rows keep reading it, so their behaviour is unchanged, as spec "Concerns"
  asks; while the list is not known it is empty, so no one reads as blocked, as today.
- **`known`** fills `KnownChat.name` and `members` from item 15's event.
- `Avatar.path` is turned into an `AvatarAnswer` with the path as given; the file's time is read in the repository,
  off the event thread.
- `ChatShared`'s messages go through the conversation's `FfiMessage.toModel()` (ConversationMappers.kt 72).
- **`FakeCoreBridge`** gets each flow as `MutableSharedFlow` or `MutableStateFlow` and records sent commands as today.

### Photos (`data/contacts/AvatarRepository.kt`, slice A)

`interface AvatarRepository`, `@Singleton class DefaultAvatarRepository @Inject constructor(bridge: CoreBridge,
@ApplicationScope scope: CoroutineScope, @AvatarDispatcher dispatcher: CoroutineDispatcher, files: FileTimes)`:

- **`val photos: StateFlow<Map<String, AvatarPhoto>>`:** small photos by id; **`val fullPhotos:
  StateFlow<Map<String, AvatarPhoto>>`:** full ones. An answer with a path puts `AvatarPhoto(path,
  files.lastModified(path))`; the version changes when the core writes a new photo to the same path, so an image
  loader keyed by both reloads it. An answer with no path removes the id (initials). Both maps are emptied when
  `bridge.chats` becomes null (stop, unlink).
- **`fun visit(): AvatarVisit`:** one per screen visit. `AvatarVisit.request(ids: Collection<String>)` queues each id
  this visit has not asked for yet; ids already asked are skipped, so a second request in the same visit sends nothing
  (spec "once per screen visit").
- **The queue,** touched only on `dispatcher` (`Dispatchers.Default.limitedParallelism(1)`): at most 4 small requests
  on their way (`AVATAR_IN_FLIGHT = 4`). A slot frees when that id's first `AvatarAnswer` comes, or after 15 seconds
  (`AVATAR_SLOT_TIMEOUT`; an offline request is held by the core and may not answer until connected). Ids leave the
  queue in the order asked; an id asked by two visits at once is sent once.
- **`fun requestFull(id: String)`:** goes to the front of the queue, so the full view does not wait behind a list.
- **`fun settled(visible: Flow<Set<String>>, scrolling: Flow<Boolean>): Flow<Set<String>>`**, a plain function in
  `data/contacts/AvatarSettle.kt`: the visible ids each time scrolling has stopped and the set has stayed the same for
  300 ms (`AVATAR_SETTLE`), so ids a fast scroll passes over are never asked for. Part 2 feeds it from each list's
  `LazyListState` and passes its output to `AvatarVisit.request`.
- **`FileTimes`:** `interface FileTimes { fun lastModified(path: String): Long }`, `RealFileTimes` with
  `java.io.File`, called on `Dispatchers.IO`; `FakeFileTimes` in `:core:testing`.

### Contacts and numbers (`data/contacts/`, slice B)

- **`ContactRepository.saved: StateFlow<List<SavedContact>>`** (`data class SavedContact(val id: String, val name:
  String, val number: String?)`, `toString` "SavedContact"): `bridge.contacts` values whose `fullName` is not blank,
  without `bridge.ownIds`, each named by `Names.display` and numbered by `formatPhone` for an `@s.whatsapp.net` id
  (null for a privacy id). Recomputed at most once a second (`throttleLatest(1.seconds)`, below), on
  `Dispatchers.Default`, so 2,000 contacts arriving one at a time do not rebuild the list 2,000 times (spec "Live").
- **`ContactOrder.kt`, `fun sections(contacts: List<SavedContact>, locale: Locale): List<ContactSection>`**
  (`ContactSection(val letter: String, val contacts: List<SavedContact>)`): a name whose first letter, decomposed
  (NFD) with marks removed and lower-cased with `Locale.ROOT`, is `a` to `z` goes in its letter's section, sorted by
  that folded name, ties by id; every other name goes in "#", after Z, sorted by `Collator.getInstance(locale)`, ties
  by id. Empty sections are left out. `letters(sections)` gives the fast scroller's letters.
- **`ChatSearch.matchesWords(name, query)`**, added to item 15's `ChatSearch.kt`: `matches(name, query)`, or each
  word of the folded query starts a word of the folded name, in order; words are split on whitespace and ASCII
  punctuation. This is the core's `util::search_matches` (util.rs 614-632) over item 15's folding, so "j d" finds "John
  Doe", "will shak" finds "William Shakespeare" and "jose" finds "José". `ChatSearchTest` gains the core's
  `search_matches` cases. **`ChatSearch.ranges(name, query): List<IntRange>`** gives one range per matched word for the
  highlight, mapped back through item 18's folded-index map.
- **`fun contactResults(contacts: List<SavedContact>, query: String): List<SavedContact>`**: the contacts whose name
  `matchesWords` the query, or whose number's digits contain the query's digits when the query, with spaces, "+",
  "-" and brackets taken out, is all digits; in the list's order.
- **`NumberRules`** (`data/contacts/NumberRules.kt`): `interface NumberRules { fun internationalPhone(input: String):
  String?; fun editorNames(name: String, first: String?): EditorNames }`, `UniffiNumberRules` calling the two
  exported functions; `FakeNumberRules` in `:core:testing` implements the same rules for JVM tests, and the Rust tests
  above pin the real ones.
- **`fun readNumber(typed: String, ownCode: String?, rules: NumberRules): String?`** (`data/contacts/Numbers.kt`):
  with a leading "+" (after trimming), `rules.internationalPhone(typed)`. Without it: null when `ownCode` is null;
  otherwise spaces, "-" and one pair of brackets are taken out, null if anything but digits is left, one leading "0"
  is dropped, and `rules.internationalPhone(ownCode + rest)` (spec "Numbers", spec question 2).
- **`ContactRepository.ownCode: StateFlow<String?>`:** `ownCountryCode(bridge.ownNumber)`.
- **`throttleLatest(period)`** (`data/Throttle.kt`): the first value at once, then at most one per `period`, the
  latest kept. Used here and for media reloads (2 seconds).

### The number check (`data/contacts/NumberCheck.kt`, slice B)

New contact's check line and New chat's "Message" row share one class. It reads item 15's `bridge.numberChecks`.

- **Request numbers:** item 15's `LinkRouter` and this class must not hand out the same number, because both read
  one flow. Part 1 moves `LinkRouter`'s `AtomicLong` into a `@Singleton class CheckRequests @Inject constructor()`
  with `fun next(): Long`, which both use. This is a code change in `LinkRouter`; item 15's documents are not edited.
- **`class NumberCheck(bridge, contacts: ContactRepository, requests: CheckRequests, scope)`**, one per screen
  (created by part 2's view model), with `state: StateFlow<CheckState>`:

```kotlin
sealed interface CheckState {
    data object Idle : CheckState                                        // nothing typed that passes
    data object Checking : CheckState
    data class OnWhatsApp(val chat: ChatId) : CheckState                 // WhatsApp's number, maybe not the typed one
    data class AlreadySaved(val chat: ChatId, val name: String) : CheckState
    data object NotOnWhatsApp : CheckState
    data object CouldNotCheck : CheckState
    data object NotConnected : CheckState
}
```

  - `fun input(digits: String?)`: null sets `Idle` at once. Otherwise, after 600 ms with no newer input
    (`CHECK_PAUSE`), a new request number and `FfiCommand.CheckNumber(request, digits)`, and `Checking`. While not
    connected (`CoreState.Running(LinkStatus.Connected)` is not the state), `NotConnected` and nothing sent.
  - `fun checkNow(digits: String)`: the same with no pause, for the "Message" row's tap and "Try again".
  - Answers: only the newest request's count (spec "Only the latest number counts"). `Checked(chat)` gives
    `AlreadySaved` when `contacts.saved` has that chat id, else `OnWhatsApp`. `Failed`: `NotOnWhatsApp` →
    `NotOnWhatsApp`; `Offline` → `NotConnected`; `CheckFailed` and `Other` → `CouldNotCheck`; `Invalid` → `Idle`. No
    answer in 20 seconds, or the link leaving Connected while checking: `CouldNotCheck` or `NotConnected`.

### Opening a chat (`data/contacts/ChatStarter.kt`, slice B)

`@Singleton class ChatStarter`: **`fun open(id: ChatId, name: String): ChatId`**. The owner's own id (in
`bridge.ownIds`) returns the "You" chat's id, the phone id. An id that `bridge.known` lacks gets
`FfiCommand.EnsureChat(id, name)` first (item 15: `INSERT OR IGNORE`, nothing sent to WhatsApp); then the id is
returned and part 2 opens the conversation. `name` is the contact's name, or the formatted number for a "Message" row
(as item 15's link router names it). An archived chat opens as it is (spec AC-9).

### Saving (`data/contacts/ContactSaver.kt`, slice B and Edit contact)

`@Singleton class ContactSaver @Inject constructor(bridge, @ApplicationScope scope, @ContactDispatcher dispatcher)`:

- **`suspend fun save(id: ChatId, first: String, last: String, syncToPhone: Boolean): SaveOutcome`**, with `enum class
  SaveOutcome { Saved, NotSaved, NotConfirmed, NotConnected, AlreadySaving }`:
  - not connected: `NotConnected`, nothing sent;
  - a save for this id already open: `AlreadySaving`, nothing sent (spec "Two Save taps");
  - the full name is `first.trim()` and `last.trim()` joined by a space, the empty one left out; the short name is
    `first.trim()`; `FfiCommand.SaveContact(id, full, short, syncToPhone)`;
  - then, on `dispatcher`, the first of: `ContactSaveAnswer` for the id with no failure, or `bridge.contacts[id]`
    showing that full name (the core sends it before its answer, and it also covers an answer lost to a reconnect):
    `Saved`; `Refused`: `NotSaved`; `NotConnected`, or the link leaving Connected: `NotConnected`; 20 seconds
    (`SAVE_TIMEOUT`): `NotConfirmed`.
- **`val lateSaves: SharedFlow<ChatId>`:** after `NotConfirmed`, the id stays watched for 5 minutes, or until the next
  `save`; when `bridge.contacts` then shows the full name, the id is emitted once. Part 2's form, still open, goes on
  as Saved (spec "No answer in 20 seconds").
- **`fun editorNames(contact: Contact): EditorNames`:** `rules.editorNames(fullName, firstName)` (spec "Edit contact").

### About (`data/contacts/AboutRepository.kt`, slice C)

`suspend fun about(id: String): String?`: null at once while not connected, with nothing sent; otherwise
`FfiCommand.FetchAbout(id)` and the first `AboutAnswer` for that id within 15 seconds, its text when not blank, else
null. Nothing is kept: no cache, no field on `Contact` (spec "About": asked once each time contact info opens, not
stored). Part 2's view model calls it once per opening.

### Blocking (`data/contacts/BlockRepository.kt`, slice C)

- **`val state: StateFlow<BlockList>`** (`bridge.blocklist`).
- **`fun ensureRead()`:** `FfiCommand.FetchBlocklist` when the list is not known and not loading (spec "The block
  list"). Contact info calls it on open.
- **`fun canBlock(id: String): Boolean`:** not one of `bridge.ownIds`, not a group (`@g.us`), not `status@broadcast`
  or a channel.
- **`fun setBlocked(id: String, blocked: Boolean): BlockResult`**, `enum class BlockResult { Sent, NotConnected,
  Busy, NotAllowed }`: `NotAllowed` when `!canBlock`; `NotConnected` while not connected, nothing sent; `Busy` while
  `state.pending` or a request of this repository is open, nothing sent; else `FfiCommand.SetBlocked(id, blocked)`
  and `Sent`.
- **`val outcomes: SharedFlow<BlockOutcome>`**, `sealed interface BlockOutcome { data class Changed(val id: String,
  val blocked: Boolean); data class Failed(val id: String, val failure: BlockFailure) }`, for the open request: the
  first `blockFailures` value fails it; `state` showing `pending == false` with the id in or out of `ids` as asked
  changes it. A change made on the phone reaches `state` only, with no outcome. After 30 seconds with neither, the
  request ends as `Failed(Refused)`, the "Try again" words.

### Groups in common (`data/contacts/CommonGroups.kt`, slice C)

- **`fun commonGroups(person: String, known: Map<String, KnownChat>): List<KnownChat>`:** groups (`kind == Group`) not
  `left` whose `members` hold `person`, archived and locked included; sorted by name with
  `Collator.getInstance(locale)`, ties by id. Member ids and chat ids are both the core's canonical form (change 016,
  `FfiChat.members`), so a person known by a privacy id is matched under that id.
- **`fun membersPreview(members: List<String>, names: Names, shown: Int = 3): MembersPreview`**:
  `MembersPreview(names: List<String>, others: Int)`: "You" first when the owner is a member, then the others'
  first names (`Names.member`) in the group's member order, up to `shown` names in all; part 2's string builds "You,
  Ada, Ben and 3 others" from it.

### Media, links and docs (`data/contacts/SharedRepository.kt`, slice D)

- **`fun lists(chat: ChatId): Flow<SharedState>`**, `sealed interface SharedState { Loading; Loaded(SharedLists);
  Failed }`: on collection, a request number (its own `AtomicLong`; the core echoes it, and no other reader shares
  this flow) and `FfiCommand.ListChatShared(chat, request)`. The `Listed` answer for the newest request gives
  `Loaded`, `Failed` gives `Failed`; older answers are ignored. Each `Changed(chat)` for this chat sends a new request,
  at most once every 2 seconds (`throttleLatest(2.seconds)`), and the last `Loaded` stays shown until the new one
  comes (spec "Live").
- **`fun count(lists: SharedLists): SharedCount`**, `SharedCount(total: Int, more: Boolean)`: the three sizes added;
  `more` when any flag is set ("500+").
- **`fun months(times: List<Long>, zone: ZoneId, now: Instant): List<MonthHeader>`**: one header per month, newest
  first, with the year only for a month of an earlier year (spec "Media").
- **`fun carousel(lists: SharedLists): List<ChatMessage>`**: the first 10 of `media` (newest first).

### Logging

Each repository logs with `android.util.Log`, level info, its own tag (`Avatars`, `Contacts`, `Blocking`, `Shared`):
the action and its outcome's class name only, and counts ("avatars: 4 in flight, 12 queued"). No id, name, number,
About, URL, title, file name or path (spec "Logs", AC-26).

### Files that change

`main/` is `src/main/kotlin/com/xenostar/zapfast/<module path>/`; `test/` is `src/test/kotlin/...` in the same
module.

| File | Change |
|---|---|
| `core/zapfast` (submodule) | moved once to the fork's merged change ("Fork requirements") |
| `rust/zapfast-ffi/src/api.rs` | edited: the commands, events, records, enums and `Debug` arms above; `FfiKnownChat`'s two fields; `Blocked`'s doc ("empty until the list is read") rewritten for its new fields |
| `rust/zapfast-ffi/src/map.rs` | edited: the mappings, `exposed` and its doc, `blocked()` with its failure, the save error text dropped |
| `rust/zapfast-ffi/src/lib.rs` | edited: `international_phone`, `editor_names`, `FfiEditorNames` |
| `rust/zapfast-ffi/src/tests.rs` | edited: the tests above; `blocklist_mapped_gives_chats_and_blocked` expects the new `Blocked` fields |
| `android/core/model/main/.../core/model/Contacts.kt` | new: the types under "The model types" |
| `android/core/model/main/.../core/model/CallingCodes.kt` | new |
| `android/core/model/main/.../core/model/Links.kt` (item 15) | edited: `KnownChat.name` and `members` |
| `android/core/model/main/.../core/model/ChatSearch.kt` (items 15, 18) | edited: `matchesWords`, `ranges` |
| `android/core/bridge/main/.../core/bridge/CoreBridge.kt` | edited: the seven new flows and their doc comments |
| `android/core/bridge/main/.../core/bridge/RealCoreBridge.kt` | edited: the event arms, the resets beside `blocked`'s, `KnownChat`'s fields |
| `android/core/bridge/main/.../core/bridge/ContactMappers.kt` | new: the mappers from the new records and enums |
| `android/core/testing/main/.../core/testing/FakeCoreBridge.kt` | edited: the new flows |
| `android/core/testing/main/.../core/testing/FakeNumberRules.kt`, `FakeFileTimes.kt` | new |
| `android/core/data/main/.../core/data/contacts/AvatarRepository.kt`, `AvatarSettle.kt`, `FileTimes.kt` | new: "Photos" |
| `android/core/data/main/.../core/data/contacts/ContactRepository.kt`, `ContactOrder.kt`, `ContactResults.kt`, `Numbers.kt`, `NumberRules.kt` | new: "Contacts and numbers" |
| `android/core/data/main/.../core/data/contacts/NumberCheck.kt`, `CheckRequests.kt`, `ChatStarter.kt`, `ContactSaver.kt` | new |
| `android/core/data/main/.../core/data/contacts/AboutRepository.kt`, `BlockRepository.kt`, `CommonGroups.kt`, `SharedRepository.kt` | new |
| `android/core/data/main/.../core/data/Throttle.kt` | new: `throttleLatest` |
| `android/core/data/main/.../core/data/link/LinkRouter.kt` (item 15) | edited: takes `CheckRequests` in place of its own `AtomicLong`; same behaviour |
| `android/core/data/main/.../core/data/DataModule.kt` | edited: `@Binds` for each interface; `@AvatarDispatcher` and `@ContactDispatcher`, each `Dispatchers.Default.limitedParallelism(1)` as `typingDispatcher`; `NumberRules` to `UniffiNumberRules`, `FileTimes` to `RealFileTimes` |
| `android/feature/onboarding/test/.../link/PhoneNumberTest.kt` | edited: the `ONBOARDING_CODES` check |
| `android/core/model/test/.../core/model/ContactsTest.kt`, `CallingCodesTest.kt` | new |
| `android/core/model/test/.../core/model/ChatSearchTest.kt` | edited: the word-start cases |
| `android/core/bridge/test/.../core/bridge/RealCoreBridgeTest.kt` | edited: the new flows, their resets, `blocked` unchanged |
| `android/core/data/test/.../core/data/contacts/*Test.kt` | new: one per file above |
| `android/core/data/test/.../core/data/link/LinkRouterTest.kt` (item 15) | unchanged; must still pass |
| `docs/system-review/05-chat-info-groups-and-contacts.md`, `10-platform.md` | edited when built: the new bridge contract and repositories |

Migrations: none. The core keeps photos and contacts as today; About is not stored.

### Order of work

1. **The fork pull request** ("Fork requirements"), merged in the fork; the submodule pointer moves in step 2's pull
   request.
2. **Bridge:** commands, events, records, `FfiKnownChat`'s fields, exported functions, `exposed`, the Rust tests.
   `cargo test` covers each mapping before any Kotlin is written.
3. **Model types** and `CallingCodes`, with their tests and the onboarding check; `ChatSearch.matchesWords` and
   `ranges`.
4. **Bridge flows**, `ContactMappers`, `FakeCoreBridge`, `RealCoreBridgeTest`. `blocked` and every existing reader of
   it stay as they are; the existing composer and chat list tests pass unchanged.
5. **Slice A data:** `AvatarRepository`, `AvatarSettle`, `FileTimes`.
6. **Slice B data:** `ContactRepository`, `ContactOrder`, `ContactResults`, `Numbers`, `NumberRules`, `CheckRequests`
   (and `LinkRouter` on it), `NumberCheck`, `ChatStarter`, `ContactSaver`.
7. **Slice C data:** `AboutRepository`, `BlockRepository`, `CommonGroups`.
8. **Slice D data:** `SharedRepository` and its functions.
9. **System reviews 05 and 10** describe the new contract; "Decided while building" holds any departure.

Each step leaves `cargo test`, detekt and the unit tests passing. Nothing calls these repositories until part 2.

### Risks

- **About through `get_user_info` for another person:** the request is the one the core makes for the owner's own
  About; it is not yet shown to answer for others, or for a privacy id. Noticed by the fork's hands-on check before
  the pointer moves: About for the test contact chat's person, on the owner's phone, in a debug build. If it answers
  nothing for everyone, the builder stops and asks the owner (the spec's line is then always left out).
- **The block list's new shape:** a reader of `Blocked`'s ids that also assumed "empty means none" keeps working,
  because `ids` is unchanged and `blocked` still reads it. Noticed by the composer and chat list tests, unchanged.
- **Media lists are large:** 500 photos and videos with their thumbnails cross the bridge in one event, a few MB at
  most, and again on each reload. Limited by the 2-second throttle and by sending a request only while the screen is
  open. Noticed by `SharedRepositoryTest` "five changes in a second send two requests" and the Rust test with 500
  items in each list.
- **Request numbers shared with item 15:** a second counter would make one screen take another's answer. Noticed by
  `NumberCheckTest` "a link check and a typed check do not cross", with `LinkRouter` and `NumberCheck` on one
  `CheckRequests`.
- **A save answer lost to a reconnect** (the core drops it on a generation change): covered by reading the name in
  `bridge.contacts`; if the save did not land, the 20-second "Couldn't confirm" stays, as the spec accepts.
- **A person under two ids** whom the core has not mapped shows twice in New chat and may be missing from a group's
  members. Accepted: ZapFast desktop has the same limit (spec "Groups in common is only as complete as the core's
  member lists").
- **Photo slots held by offline requests:** each frees after 15 seconds, so a long offline list moves 4 requests
  every 15 seconds; the core sends them all once connected anyway.

### Proof

Rows marked "(data)" have a screen half that part 2 shows; this part shows the rest.

| Criterion | Shown by |
|---|---|
| AC-2 (data) | `AvatarSettleTest` (virtual time: a fast scroll then a stop asks only for the ids on screen after 300 ms); `AvatarRepositoryTest`: once per visit, a second visit asks again, at most 4 in flight, a slot freed by the answer and by 15 seconds, the full request first, a new version for a rewritten file; the core's 24-hour rule is the core's (`fetch_avatar`), not retested |
| AC-5 (data) | `ContactRepositoryTest`: only saved contacts, the owner left out, profile-name-only people left out; `ContactOrderTest`: Latin A to Z ignoring case and accents, letter headers, "#" with Devanagari and digit-first names after Z |
| AC-7 (data) | `ChatSearchTest` word-start and accent cases (the core's `search_matches` cases); `ContactResultsTest`: number digits with spaces, "+" and brackets, order kept |
| AC-8 (data) | `NumbersTest`: with "+", without it in the owner's country, a leading 0, the owner's country unknown, non-digits; `NumberCheckTest`: each `CheckState`, not connected with nothing sent, the owner's own number answered |
| AC-9 (data) | `ChatStarterTest`: a chat in `known` (listed, archived) opens with no command; an unknown one gets `EnsureChat` under the contact's name; the owner's number opens the "You" chat |
| AC-10 (data) | `NumberCheckTest` (virtual time): typed in parts, one request after 600 ms; a newer number ignores the older answer; `AlreadySaved` with the contact's name; 20 seconds with no answer |
| AC-11 (data) | `ContactSaverTest`: the command's full name, short name and switch under WhatsApp's id; saved by the answer and by the contacts update; refused; not connected before and during; 20 seconds then a late save on `lateSaves`; a second call while open sends nothing |
| AC-12 (data) | `CallingCodesTest`: `splitCode` for "442079460000" (44) and a code outside onboarding's list; the codes are prefix-free; `ownCountryCode` unknown |
| AC-13 (data) | `ContactSaverTest.editorNames` with `FakeNumberRules`; the Rust `editor_names_are_the_cores` |
| AC-16 (data) | `ChatStarterTest` and `CommonGroupsTest` for a person with no chat; the rows are part 2's |
| AC-17 (data) | `AboutRepositoryTest`: text, blank, none, not connected with nothing sent, 15 seconds, a late answer after the timeout ignored, nothing kept between calls; the fork's tests; Rust `the_core_answers_about_without_a_connection` |
| AC-18 (data) | `CommonGroupsTest`: 0, 1 and 4 groups, archived and locked kept, left dropped, a privacy-id member; `membersPreview` with the owner and more than three |
| AC-19 (data) | item 17's `ChatActionRepositoryTest` covers mute; contact info's rows are part 2's |
| AC-20 (data) | `BlockRepositoryTest`: `ensureRead` only when not known and not loading; sent, not connected, busy, not allowed (the owner, a group); changed; each failure; 30 seconds; a phone change reaches `state` with no outcome; `RealCoreBridgeTest`: `blocked` is the same set as before for each `Blocked` |
| AC-22 (data) | item 17's tests cover clear and delete; `SharedRepositoryTest`: a clear's `Changed` reloads to empty lists |
| AC-23 (data) | `SharedRepositoryTest`: newest request only, a failure, five changes in a second give one reload within 2 seconds; `count` with "500+"; `months` across a year; `carousel` 10 |
| AC-24 | the Rust tests under "Bridge contract" |
| AC-26 (data) | `ContactsTest` (every `toString`); Rust `debug_hides_contact_fields`; each repository test checks its log lines with a fake logger for no id, name or number |
| AC-27 (data) | `ContactRepositoryTest`: 2,000 contacts at once and one at a time give at most one list a second (virtual time); a removed contact leaves `saved` |
| AC-29 (data) | `ContactOrderTest`: two contacts with the same name both listed, ordered by id; a 120-character name sorted by its first letter |

AC-1, AC-3, AC-4, AC-6, AC-14, AC-15, AC-21, AC-25 and AC-28 are part 2's.

**Commands** (CLAUDE.md's table): the fork's checks; the core build, `.\scripts\wsl-build-core.ps1`; the bridge,
`cargo fmt --all --check`, `cargo clippy --locked --all-targets -- -D warnings`, `cargo test --locked`; then module
first (`:core:model`, `:core:bridge`, `:core:testing`, `:core:data`, `:feature:onboarding`: compile, detekt, unit
tests), then `spotlessCheck detekt lint test verifyRoborazziDebug`. No phone test in part 1 beyond the About check
under "Risks".

**Hands-on:** part 1 changes nothing on screen. The fork's About check uses the test contact chat (its name and
number stay out of the repo).

### Part 2 (outline; detailed after steps 3a and 3b merge)

- **Where the screens live:** contact info, the full photo view and Media, links and docs in `:feature:chatinfo`
  (today an empty module); New chat, New contact, Edit contact and the Join dialog in `:feature:chats` beside the
  list, with the new-chat button and its menu. Onboarding's `Country` list and its strings move to a shared module so
  New contact's Country uses the same names.
- **Avatars:** `ShapeAvatar`'s `image` filled from `AvatarRepository.photos` through Coil on every screen spec
  "Profile photos" lists, with the fade-in; each list feeds `settled` from its scroll state.
- **View models:** `NewChatViewModel` (sections, search, the "Message" row on `NumberCheck`), `NewContactViewModel`
  (the form, the check line, the switch, `ContactSaver`, the discard dialog), `ContactInfoViewModel` (name, number,
  About once per opening, block, Notifications, clear and delete on item 17, groups in common, the media row and
  carousel), `SharedViewModel` (tabs, months, the 500 footer).
- **The conversation:** the header tap (step 3a's top bar), mention taps, and the Unblock button on spec 018's line,
  with the refused send's new words.
- **Strings, screenshots and UI tests** for every word and AC above, against DESIGN ChatsFab, NewChat, NewContact,
  ContactInfo and MediaDocs (light, dark, right to left, 200 % text); DESIGN §11's lines for these screens updated as
  spec "Concerns" says; the hands-on runs of AC-25.

### Rejected alternatives

- **A Kotlin copy of the core's number rule and name split:** two copies would drift; the bridge exports the core's
  own, as item 15 does for links.
- **Keeping About on `Contact`:** the spec keeps it off the device; a field would invite caching.
- **Replacing `CoreBridge.blocked` with the new state:** four readers would change for no new behaviour; the new
  state sits beside it.
- **Telling a save from `Event::Info` and `Event::Error` texts:** the owner chose the typed event (spec question 5).
- **Asking for every photo at start:** one request per chat on every start; the settle rule asks only for what is
  seen.
- **Item 12's album command for the media tab:** it pages photos and videos only; the info panel's list has docs and
  links with their 500 limits (spec "Bridge", slice D).
- **One shared request counter for media lists too:** `ChatShared` has one reader, so its own counter is enough.

## Concerns

- **Overlaps** (2026-12-22): items 15, 16 and 18 each edit `KnownChat` or `ChatSearch`; this plan only adds fields and
  functions beside theirs. Item 18's contact results use `ChatSearch.matches` (a contains match); New chat uses
  `matchesWords`, which finds everything `matches` finds and more. Item 18's builder may switch to it for the one
  name match spec "Concerns" asks for; item 18's documents are not edited here. Item 20's contact cards open the
  phone's own new-contact form for now (item 20, intent question 3), not this item's New contact; part 2's New
  contact takes a name and number so item 20 can move to it later. Item 17's mute, clear and delete are reused as they
  are. Item 22 reuses `SharedRepository` for group info. Item 28 owns the owner's own About.
- **Fork pull requests:** items 18, 20 and this item each make one; CLAUDE.md asks for one pointer move per item, and
  the owner may combine moves when building them together.

## Questions for the owner

1. **EGM review of this plan:** run it before you agree to the plan (it is installed for this session only)?
   Recommendation: run it, as for the spec.

## Decided while building

None.
