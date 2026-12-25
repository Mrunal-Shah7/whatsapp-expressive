# Plan: contacts, new chat and contact info

**Status:** Agreed (owner, 2026-12-22)
**Triage:** [TR-063](../../triage.md) · **Spec:** [spec.md](spec.md) · **Branch:** `feature/contacts-data` from
`main`; part 2 on `feature/contacts-screens` (see "Two parts")
**EGM review:** plan 2026-12-22: 2 blocker, 30 major, 35 nit; 60 fixed, 0 contested, 0 escalated, 7 declined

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
- **Part 2, "Part 2: the screens" below (2026-12-25, after the overhaul merged in PR 130):** the screens, view
  models, strings, navigation and hands-on runs.
- **When building starts:** after the UI overhaul is done and items 15, 16, 17 and 18 have merged (this plan uses
  their pieces, next section), in the owner's own Claude Code session; nothing is built in this environment (owner,
  2026-12-22).

### What part 1 needs from items 15, 16, 17 and 18

They are built and merged before this item, so this plan adds none of their pieces. If one of them is not merged
when building starts, the builder stops and asks the owner.

- **Item 15** ([plan 030](../030-share-and-links/plan.md), agreed): `FfiCommand::CheckNumber`, `FfiCommand::EnsureChat`,
  `CoreBridge.numberChecks` (`NumberCheckEvent`), `CoreBridge.known` (`KnownChat`, every chat but channels and
  Status, with `archived`, `locked` and `left`), `model/ChatSearch.kt` (`matches`), `model/Initials.kt`, and the
  invite sheet's `InviteRepository` and `LinkParser.inviteCode` for Join via invite link.
- **Item 16** ([plan 031](../031-message-notifications/plan.md), agreed): adds `unread` and `mutedUntilMs` to
  `KnownChat`. This plan adds two more fields after item 16's (see "Bridge contract").
- **Item 17** ([plan 032](../032-chat-list-actions/plan.md), agreed): `ChatActionRepository` (`mute`, `clear`,
  `delete`, `outcomes`), which contact info's Notifications, Clear chat and Delete chat call; `ChatRepository.chat(id)`
  for a chat that is listed or archived.
- **Item 18** ([plan 033](../033-search-and-starred/plan.md), agreed): `ChatSearch.range`, the highlight New chat's
  matches reuse.

### Fork requirements

One fork pull request on `Mrunal-Shah7/zapfast`, branch `android-core`, made by the owner from their computer
(CLAUDE.md: changes to the core go in the fork's clone, `~/src/zapfast-fork`, by pull request inside the fork;
"Bundle core changes": this is the item's only fork change). This repository then moves its submodule pointer once,
in the bridge pull request (see "Concerns" for items 18 and 20's fork pull requests). Paths are in
`core/zapfast/src/` at `f3e6f0b`; `worker.rs` is `backend/worker.rs` and `worker/blocking.rs` is
`backend/worker/blocking.rs`.

The fork's checks are the ones its CI runs on a pull request to `android-core`: `.github/workflows/ci.yml` (as plan
033 lists them) and `.github/workflows/android-core.yml` (the core-only build the app embeds), plus CLAUDE.md's
`cargo test --locked --no-default-features --features core` in `core/zapfast`.

1. **About.**
   - `backend.rs`, beside `FetchAvatar` (366): `Command::FetchAbout { id: String }` ("Asks WhatsApp for one person's
     About; answered by `Event::About`") and the internal `Command::AboutFetched { generation: u64, id: String, about: Option<String> }`.
   - `backend.rs`, beside `Avatar` (1440): `Event::About { id: String, about: Option<String> }` ("A person's About,
     or `None` when they have none, hide it, the request failed or there is no connection").
   - `worker.rs`, `handle_command`: `FetchAbout` finds `(self.connected_client(), Self::jid_of(&id))`; with either
     missing it emits `About { id, about: None }` at once. Otherwise it spawns
     `client.contacts().get_user_info(std::slice::from_ref(&jid))`, the request the worker already makes for the
     owner's own About (worker.rs 4485-4500), and reads `info.get(&jid).and_then(|info| info.status.clone())
     .filter(|about| !about.is_empty())`; an error gives `None` and logs `log::debug!("about not fetched")`, with no
     id and no error text (the text may carry the id). The task sends `AboutFetched { generation, id, about }`, with
     the connection generation taken when the request was sent, as `ContactSaved` carries one; its arm emits `About`
     with the text when the generation still matches, and `About { about: None }` when it does not, so the app
     always gets an answer.
   - **The private-content gate:** `emit()` (worker.rs 2141-2181) holds back per-person content while
     `!privacy_ready`. `About` is per-person content, so it joins that list (the app then times out to "no About",
     "About" below). `ContactSaveFinished` carries no name or text, so it does not.
   - Nothing is stored: `About` is not written to the archive or the contacts table.
2. **The save result.**
   - `backend.rs`, beside `ContactFailed` (1631): `Event::ContactSaveFinished { id: String, failure:
     Option<SaveFailure> }` and `pub enum SaveFailure { Offline, Refused }` (`Clone, Copy, Debug, PartialEq, Eq`).
   - `worker.rs` `save_contact` (7538): the branch with no client or no jid emits `ContactSaveFinished { id, failure:
     Some(Offline) }` after today's `Event::Error("Not connected to WhatsApp")`.
   - The `Command::ContactSaved` arm (8580-8608): with an error, `ContactSaveFinished { id, failure: Some(Refused) }`
     after today's `Event::Error("Could not save contact: …")`; on success, `ContactSaveFinished { id, failure: None }`
     as the arm's last event, after `Event::Contacts(vec![stored])`, `Event::Info` and `emit_chat`, so the new name is
     in the app before the answer (while `!privacy_ready` the gate holds back `Contacts`, and the app goes by the
     answer alone, "Saving" below). A generation mismatch still emits nothing.
3. **The desktop keeps its behaviour.** Its `Info` toast and `Error` toast for a save stay; `src/app.rs`'s event match
   (`apply_backend_event`, 3716) gets one arm that ignores `About` and `ContactSaveFinished` if the match has no catch-all.
   Any other exhaustive match on `Command` or `Event` in the fork that the compiler names gets the same.
4. **Tests** (in `worker.rs`, beside the contact tests):
   - `fetch_about_without_a_connection_answers_none`;
   - `about_fetched_is_passed_on`: `AboutFetched { about: Some("Hi") }` gives `About` with it, `None` gives `None`,
     and an old generation gives `About { about: None }`;
   - `about_waits_for_privacy`: `About` is held back while `!privacy_ready`;
   - `save_contact_without_a_client_reports_offline`: `Error` then `ContactSaveFinished { failure: Some(Offline) }`;
   - `contact_saved_reports_its_result`: an error gives `Error` then `Refused`; success gives `Contacts`, `Info`,
     any `ChatUpdated`, then `ContactSaveFinished { failure: None }` last; an old generation gives nothing.

Nothing else in the core changes. The other commands and events this item uses exist at `f3e6f0b` (`backend.rs`):
`FetchBlocklist` (165), `SetBlocked { chat, blocked }` (166), `FetchAvatar { id, full }` (366), `ListChatShared {
chat, request }` (411), `SaveContact { id, full_name, first_name, to_phone }` (919), and the events `Blocklist {
state, error }` (1250), `ChatShared { request, result }` (1353), `ChatSharedChanged(ChatId)` (1360), `Contacts`
(1424) and `Avatar { id, full, path }` (1440).

What the core already does, which this plan relies on:
- **The block list is read on connect** (worker.rs 4415, `self.fetch_blocklist()` in `Connected`). A read while one
  is running or a change is on its way does nothing (`blocking.rs`, `fetch_blocklist`). One change at a time:
  `set_blocked` returns without an answer while one is pending, and also while the list is not known
  (`begin_change()`, blocking.rs 59-67; `set_blocked`, worker/blocking.rs 69-96), so two Block taps send one
  request. An id the core cannot block is ignored with no answer: `blocking::eligible` (blocking.rs 77-81) allows only
  ids ending `@s.whatsapp.net` or `@lid`. The app asks for neither case ("Blocking" below).
- **The private-content gate:** while `!privacy_ready`, `emit()` (worker.rs 2141-2181) holds back `Blocklist`,
  `Contacts`, `ChatShared`, `ChatSharedChanged` and other per-person events; this plan's time limits cover what the
  app then never hears.
- **Photos** (`fetch_avatar`, worker.rs 11305): a kept file under 24 hours old (`AVATAR_FRESH`, worker.rs 87)
 is the answer
  and nothing is asked; a zero-length file is "no photo" (`path: None`). An older file is sent at once, then WhatsApp
  is asked. While not connected, the request waits (`pending_avatars`) and nothing is sent until connected. A new
  photo is written to the same path.
- **Media, links and docs** (`load_chat_media`, worker.rs 11445; `ChatMedia::collect`, model.rs 717): each list holds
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
    docs_more: bool, links_more: bool }` and `FfiSharedLink { message_id: String, timestamp_ms: i64, url: String,
    title: Option<String> }`. `timestamp_ms` is the core's `ChatLink.timestamp` (Unix seconds, model.rs 681) times
    1000 with `saturating_mul`, as `messages.rs` fills `time_ms`. `media` and `docs` are the conversation's own
    message records (`messages::message`), so the app reuses their mappers and thumbnails. Debug: the request and
    the three counts and flags; `FfiSharedLink` is added to `redacted_debug!`.
  - `ChatSharedChanged { chat: String }`. Debug: the variant only.
  - **Derives:** the new records (`FfiChatShared`, `FfiSharedLink`, `FfiEditorNames`) are `#[derive(uniffi::Record,
    Clone, PartialEq, Eq)]` and the new enums (`FfiSaveFailure`, `FfiBlockFailure`) `#[derive(uniffi::Enum, Clone,
    Copy, Debug, PartialEq, Eq)]`, because `FfiEvent` derives `PartialEq, Eq`. All live in `api.rs`, where
    `redacted_debug!` is (api.rs 521).
- **`api.rs`, item 15's `FfiKnownChat` gains** `name: String` and `members: Vec<String>` (as `FfiChat`'s: a group's
  canonical member ids, empty otherwise), for groups in common across archived and locked groups (spec "Bridge",
  slice C). Its `Debug` adds the number of members, never the ids or the name.
- **`lib.rs`, exported functions** (`#[uniffi::export]`, added to the `pub use` list, as item 15's link parsers; they
  need no running core):
  - `international_phone(input: String) -> Option<String>` from `zapfast::util::international_phone` (util.rs 10):
    the digits when the input passes the core's rule, else `None`;
  - `editor_names(name: String, first: Option<String>) -> FfiEditorNames` from `zapfast::util::editor_names` (util.rs
    266); `FfiEditorNames { first: String, last: String }` is declared in `api.rs`.
- **`map.rs`, commands:** the six above. `exposed` adds `FetchAvatar`, `FetchAbout`, `SaveContact`, `FetchBlocklist`,
  `SetBlocked` and `ListChatShared`, and its doc list names change 036. `BlocklistFetched`, `BlockedSet`,
  `ContactSaved` and `AboutFetched` stay unexposed.
- **`map.rs`, events:**
  - `Event::Avatar` → `Avatar`; `Event::About` → `About`;
  - `Event::ContactSaveFinished` → `ContactSaveFinished`, `Offline` → `Offline`, `Refused` → `Refused`;
  - `Event::Blocklist { state, error }` → `Blocked` with `failure` from `error`; `BlocklistMapped` still adds `Blocked`
    from its state, with `failure: None`; `blocked()` takes `(&Blocklist, Option<Failure>)`;
  - `Event::ChatShared { request, result: Ok(media) }` → `ChatShared`; `Err(_)` → `ChatSharedFailed { request }`
    (the text is not passed on; the app has its own words). `shown()` (map.rs 541) only leaves out Status and
    channels and cannot see locks; locked chats are left out in Kotlin ("Media, links and docs");
  - `Event::ChatSharedChanged(chat)` → `ChatSharedChanged`;
  - `Event::Error(text)` whose text starts with `"Could not save contact: "` → nothing: `ContactSaveFinished` says it.
    The app shows the core's general errors only on onboarding (`LinkViewModel`), where a save error would be out of
    place.
  - `Event::Info` stays not heard.
- **Tests (`tests.rs`):**
  - `contact_commands_are_exposed_and_map`: each new `FfiCommand` to its core variant, `exposed` true;
  - `avatar_about_and_save_events_map`, including `path: None` and both save failures;
  - `blocked_carries_the_list_state`: not known (empty ids, `known` false), known and empty, loading, pending, read
    failed, each failure; `BlocklistMapped` gives `Chats`, `KnownChats` and `Blocked` with `failure: None`;
  - `chat_shared_maps`: three lists with their flags, 500 items in each, link times in milliseconds, a failure, a
    change;
  - `known_chats_carry_names_and_members`;
  - `international_phone_is_the_cores` and `editor_names_are_the_cores`: the exported functions on the cases of the
    core's own tests in util.rs;
  - `the_core_answers_about_without_a_connection`: sends `FetchAbout` to a core with no client and maps its `About {
    about: None }`, as item 15's `the_core_reports_a_bad_number`;
  - `save_error_text_is_not_passed_on`;
  - `debug_hides_contact_fields`: every new command, event and record.
  - **Existing tests that change:** the `debug_hides…` test's `FfiEvent::Blocked { ids }` (tests.rs about line 1852)
    and `blocklist_mapped_gives_chats_and_blocked` get the new `Blocked` fields; item 15's tests that build
    `FfiKnownChat` get `name` and `members`. Their assertions stay the same.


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
data class SharedLink(val messageId: String, val timeMs: Long, val url: String, val title: String?)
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

// The repositories' own types (CLAUDE.md: repositories expose `core:model` types), in the same file:
data class SavedContact(val id: String, val name: String, val number: String?) // toString "SavedContact"
data class ContactSection(val letter: String, val contacts: List<SavedContact>)
sealed interface CheckState { /* "The number check" */ }
enum class SaveOutcome { Saved, NotSaved, NotConfirmed, NotConnected, AlreadySaving }
enum class BlockResult { Sent, NotConnected, NotKnown, Busy, NotAllowed }
sealed interface BlockOutcome { /* "Blocking" */ }
sealed interface SharedState { /* "Media, links and docs" */ }
data class SharedCount(val total: Int, val more: Boolean)
data class MonthHeader(val year: Int?, val month: Int, val firstIndex: Int) // year null for the current year
data class MembersPreview(val names: List<String>, val others: Int)
```

The core's `Offline` (save and block failures) is `NotConnected` in Kotlin, the word the app's other states use.

`main/.../core/model/CallingCodes.kt`, new:
- `ONBOARDING_CODES = listOf("91", "1", "44", "971", "61", "65", "49")`: onboarding's list in its order (change 007,
  `Country.kt`). Onboarding's `PhoneNumberTest` gains `assertEquals(ONBOARDING_CODES, COUNTRIES.dropLast(1).map {
  it.code })`, so the two cannot drift; onboarding itself is unchanged.
- `ALL_CODES: Set<String>`: every country calling code assigned in ITU-T E.164, copied once from the ITU's list with
  its date in a comment, the non-geographic ones (800, 808, 870, 881 to 883, 888, 979) included. Country codes are
  prefix-free, which `CallingCodesTest` checks (no code starts another).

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
  repositories collect them from creation in the application scope, or, for a one-off answer (About, a save, a block
  change), start collecting before they send the command (`onSubscription` or `CoroutineStart.UNDISPATCHED`),
  because the core can answer at once (About with no connection).
- **`blocklist: StateFlow<BlockList>`**: `BlockList(emptySet(), known = false, …)` until the first `Blocked`, and
  again where `blocked` resets today (RealCoreBridge.kt 192, and on Unlinked or LoggedOut). **`blockFailures:
  SharedFlow<BlockFailure>`**: each `Blocked` with a `failure`, not replayed.
- **`blocked: StateFlow<Set<String>>` stays**, filled from the same event as today. Its readers
  (`ComposerRepository.blocked`, ComposerRepository.kt 89, and through it the top-level `writable(summary, blocked)`
  in Writable.kt 12, `ConversationViewModel`, `ComposerController` and `ChatsViewModel`) keep reading it, so their
  behaviour is unchanged, as spec "Concerns" asks; while the list is not known it is empty, so no one reads as
  blocked, as today.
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
  on their way (`AVATAR_IN_FLIGHT = 4`). The core answers a kept photo over 24 hours old at once and then asks
  WhatsApp, so the first answer does not mean the request is done. A slot frees on an answer with no path, or whose
  file was modified less than 24 hours ago (`AVATAR_FRESH`, the core's rule), or after 15 seconds
  (`AVATAR_SLOT_TIMEOUT`; an offline request is held by the core and may not answer until connected). Every answer
  still updates the photo at once. Ids leave the queue in the order asked; an id asked by two visits at once is sent
  once. A visit ends when its screen leaves; ids it queued and has not sent are dropped.
- **`fun requestFull(id: String)`:** goes to the front of the queue and takes the next free slot like the others, so
  the full view does not wait behind a list and the 4 are never exceeded; only an answer with `full = true` frees it.
- **`fun settled(visible: Flow<Set<String>>, scrolling: Flow<Boolean>): Flow<Set<String>>`**, a plain function in
  `data/contacts/AvatarSettle.kt`: the visible ids each time scrolling has stopped and the set has stayed the same for
  300 ms (`AVATAR_SETTLE`), so ids a fast scroll passes over are never asked for. Part 2 feeds it from each list's
  `LazyListState` and passes its output to `AvatarVisit.request`.
- **`FileTimes`:** `interface FileTimes { fun lastModified(path: String): Long }`, `RealFileTimes` with
  `java.io.File`; the repository calls it with `withContext(io)`, an injected `@IoDispatcher`
  (`Dispatchers.IO`), so tests pass a test dispatcher. `FakeFileTimes` in `:core:testing`.


### Who builds what

Every repository below is an `interface` with a `@Singleton class Default… @Inject constructor(…)` beside it, bound
with `@Binds` in `DataModule`, as `ChatRepository` and `MediaRepository` are; part 2's view model tests get fakes of
the interfaces in `:core:testing`. The plain functions (`sections`, `contactResults`, `readNumber`, `commonGroups`,
`membersPreview`, `count`, `months`, `carousel`, `settled`, `throttleLatest`) are top-level and take everything they
use as parameters. The new dispatcher qualifiers `@AvatarDispatcher`, `@ContactDispatcher` and `@IoDispatcher` live
in `data/contacts/ContactQualifiers.kt` and are provided in `DataModule` (the first two
`Dispatchers.Default.limitedParallelism(1)` as `typingDispatcher`, the third `Dispatchers.IO`).

**One contact list, one name match** (spec "Concerns"): New chat and item 18's search read `ContactRepository.saved`
for contacts and `ChatSearch.matchesWords` for names. Part 1 changes item 18's `results(…)`
(`data/search/SearchResults.kt`) to take `saved` in place of `bridge.contacts` (both keep contacts with a full name)
and to match contact and chat names with `matchesWords`, a code change; item 18's documents are not edited, and its
tests keep their assertions except where a word-start match now finds more. Item 15's share sheet lists chats, not
contacts (plan 030, `PickerRows`), so it has nothing to share here beyond `matchesWords` for its search box.

### Contacts and numbers (`data/contacts/`, slice B)

- **`ContactRepository`** (`DefaultContactRepository(bridge, @ContactDispatcher dispatcher, @ApplicationScope
  scope)`). **`saved: StateFlow<List<SavedContact>>`:** `bridge.contacts` values whose `fullName` is not blank,
  without `bridge.ownIds`, each named by its `fullName` and numbered by `formatPhone` for an `@s.whatsapp.net` id
  (null for a privacy id). Recomputed at most once a second (`throttleLatest(1.seconds)`, below), on `dispatcher`,
  so 2,000 contacts arriving one at a time do not rebuild the list 2,000 times (spec "Live").
  `ContactRepositoryTest` runs on Robolectric (`@RunWith(AndroidJUnit4::class)`, as `AcknowledgmentStoreTest`),
  because `formatPhone` reaches `PhoneNumberUtils`.
- **`ContactOrder.kt`, `fun sections(contacts: List<SavedContact>, locale: Locale): List<ContactSection>`**: a name
  whose first letter, decomposed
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
  latest kept. Used here and for media reloads (2 seconds). So five values within one second give two: the first,
  and the fifth once the period ends (`ThrottleTest`).

### The number check (`data/contacts/NumberCheck.kt`, slice B)

New contact's check line and New chat's "Message" row share one class. It reads item 15's `bridge.numberChecks`.

- **Request numbers:** item 15's `LinkRouter` and this class must not hand out the same number, because both read
  one flow. Part 1 moves `LinkRouter`'s `AtomicLong` into a `@Singleton class CheckRequests @Inject constructor()`
  with `fun next(): Long`, which both use. This is a code change in `LinkRouter`; item 15's documents are not edited.
- **`class NumberCheck`**, one per screen, with `state: StateFlow<CheckState>`. Feature modules never see
  `core:bridge` (CLAUDE.md, TRD §6.2), so part 2's view model gets one from **`class NumberCheckFactory @Inject
  constructor(bridge, contacts: ContactRepository, requests: CheckRequests)`** with `fun create(scope:
  CoroutineScope): NumberCheck` (the view model's scope).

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

  - `fun input(digits: String?)`: null sets `Idle` at once. Otherwise `Checking` at once, and after 600 ms with no
    newer input (`CHECK_PAUSE`) a new request number and `FfiCommand.CheckNumber(request, digits)`. While the state
    is not `CoreState.Running(LinkStatus.Connected)`: `NotConnected`, nothing sent; when the link becomes Connected
    with digits still typed, the check runs by itself.
  - `fun checkNow(digits: String)`: the same with no pause, for the "Message" row's tap and "Try again".
  - Only the newest request's answer counts (spec "Only the latest number counts"). `Checked(chat)` gives
    `AlreadySaved` when `contacts.saved` has that chat id, else `OnWhatsApp`; the owner's own number gives
    `OnWhatsApp` (the core answers it like any number, and `ChatStarter` opens the "You" chat). `Failed`:
    `NotOnWhatsApp` → `NotOnWhatsApp`; `Offline` → `NotConnected`; `CheckFailed` and `Other` → `CouldNotCheck`;
    `Invalid` → `Idle`.
  - No answer in 20 seconds: `CouldNotCheck`. The link leaving Connected while checking: `NotConnected`.

### Opening a chat (`data/contacts/ChatStarter.kt`, slice B)

`ChatStarter` (`DefaultChatStarter(bridge)`): **`suspend fun open(id: ChatId, name: String): StartResult`**,
`sealed interface StartResult { data class Open(val chat: ChatId); data object Unavailable }` in Contacts.kt. It first
waits for `bridge.known` to be non-null after a cold start, as item 15's `LinkRouter` does. The owner's own id (in
`bridge.ownIds`) gives `Open` with the "You" chat's id, the phone id. A chat that `known` marks `locked` gives
`Unavailable`, as item 15's link router does (part 2 says the chat can't be opened here). An id that `known` lacks
gets `FfiCommand.EnsureChat(id, name)` first (item 15: `INSERT OR IGNORE`, nothing sent to WhatsApp); then `Open`.
`name` is the contact's name, or the formatted number for a "Message" row (as item 15's link router names it). An
archived chat opens as it is (spec AC-9).

### Saving (`data/contacts/ContactSaver.kt`, slice B and Edit contact)

`ContactSaver` (`DefaultContactSaver(bridge, rules: NumberRules, @ApplicationScope scope, @ContactDispatcher
dispatcher)`):

- **`suspend fun save(id: ChatId, first: String, last: String, syncToPhone: Boolean): SaveOutcome`**, with `enum class
  SaveOutcome { Saved, NotSaved, NotConfirmed, NotConnected, AlreadySaving }`:
  - not connected: `NotConnected`, nothing sent;
  - a save for this id already open: `AlreadySaving`, nothing sent (spec "Two Save taps");
  - the full name is `first.trim()` and `last.trim()` joined by a space, the empty one left out; the short name is
    `first.trim()`, sent as `Some` (a blank first name sends `None`; part 2's form only enables Save when the full
    name is not blank); `FfiCommand.SaveContact(id, full, short, syncToPhone)`, sent after collecting the answers has
    started;
  - then, on `dispatcher`, the first of these decides:

| What comes | `SaveOutcome` |
|---|---|
| `ContactSaveAnswer` for the id with no failure | `Saved` |
| a `bridge.contacts` change, after the command was sent, that gives the id this full name (covers an answer lost to a reconnect; a name that was already this one does not count) | `Saved` |
| `ContactSaveAnswer` with `Refused` | `NotSaved` |
| `ContactSaveAnswer` with `NotConnected`, or the link leaving Connected | `NotConnected` |
| 20 seconds (`SAVE_TIMEOUT`) with none of these | `NotConfirmed` |

- **`val lateSaves: SharedFlow<ChatId>`:** after `NotConfirmed`, the id stays watched for 5 minutes, or until the next
  `save`; a `ContactSaveAnswer` with no failure, or a `bridge.contacts` change to the full name, emits the id once.
  Part 2's form, still open, goes on as Saved (spec "No answer in 20 seconds").
- **`fun editorNames(contact: Contact): EditorNames`:** `rules.editorNames(contact.fullName.orEmpty(),
  contact.firstName)` (spec "Edit contact").

### About (`data/contacts/AboutRepository.kt`, slice C)

`AboutRepository` (`DefaultAboutRepository(bridge)`): **`suspend fun about(id: String): String?`**: null at once while
not connected, with nothing sent; otherwise `FfiCommand.FetchAbout(id)`, sent after collecting `abouts` has started,
and the first `AboutAnswer` for that id within 15 seconds (`ABOUT_TIMEOUT`), its text when not blank, else null.
Nothing is kept: no cache, no field on `Contact` (spec "About": asked once each time contact info opens, not stored).
Part 2's view model calls it once per opening. The 15-second bound is this plan's: spec AC-17's "appears when it
arrives" holds within it, and an answer after it is ignored (the row stays left out until the next opening), so a
call never hangs, for instance while the core's private-content gate holds the answer back.

### Blocking (`data/contacts/BlockRepository.kt`, slice C)

`BlockRepository` (`DefaultBlockRepository(bridge, @ApplicationScope scope)`):

- **`val state: StateFlow<BlockList>`** (`bridge.blocklist`).
- **`fun ensureRead()`:** `FfiCommand.FetchBlocklist` when the list is not known and not loading (spec "The block
  list"). Contact info calls it on open.
- **`fun canBlock(id: String): Boolean`:** the core's own allow-list (`blocking::eligible`): the id ends
  `@s.whatsapp.net` or `@lid`, and is not one of `bridge.ownIds`.
- **`fun setBlocked(id: String, blocked: Boolean): BlockResult`**: `NotAllowed` when `!canBlock`; `NotConnected`
  while not connected, nothing sent; `NotKnown` while `!state.known` (the core would ignore it; part 2's row is
  disabled with "Checking…" then anyway), nothing sent; `Busy` while `state.pending` or a request of this repository
  is open, nothing sent; else `FfiCommand.SetBlocked(id, blocked)`, sent after collecting `blockFailures` has
  started, and `Sent`.
- **`val outcomes: SharedFlow<BlockOutcome>`**, `sealed interface BlockOutcome { data class Changed(val id: String,
  val blocked: Boolean); data class Failed(val id: String, val failure: BlockFailure) }`, for the open request: the
  first `blockFailures` value fails it; `state` showing `pending == false` with the id in or out of `ids` as asked
  changes it. A change made on the phone reaches `state` only, with no outcome. After 30 seconds with neither, the
  request ends as `Failed(Refused)`, which part 2 shows with spec's "Couldn't change this contact's block. Try
  again…" message.

### Groups in common (`data/contacts/CommonGroups.kt`, slice C)

- **`fun commonGroups(person: String, known: Map<String, KnownChat>?, locale: Locale): List<KnownChat>`:** empty
  while `known` is null; otherwise groups (`kind == Group`) not `left` whose `members` hold `person`, archived and
  locked included (spec "Groups in common"; what a tap on a locked one does is part 2's, through `ChatStarter`'s
  `Unavailable`); sorted by name with `Collator.getInstance(locale)`, ties by id. Member ids and chat ids are both the core's canonical form (change 016,
  `FfiChat.members`), so a person known by a privacy id is matched under that id.
- **`fun membersPreview(members: List<String>, own: Set<String>, names: Names, shown: Int = 3): MembersPreview`**:
  "You" first when the owner (any of `own`) is a member, then the other members' first names (`Names.member`) in the
  group's member order, the person whose contact info this is included, up to `shown` names in all, and the rest
  counted in `others`; part 2's string builds "You, Ada, Ben and 3 others" from it. `names` is part 2's, built with
  its "You" and "Unknown" strings, as the conversation's is.

### Media, links and docs (`data/contacts/SharedRepository.kt`, slice D)

- **`SharedRepository`** (`DefaultSharedRepository(bridge)`). **`fun lists(chat: ChatId): Flow<SharedState>`**,
  `sealed interface SharedState { Loading; Loaded(SharedLists); Failed; Unavailable }`:
  - a chat that `bridge.known` marks `locked` gives `Unavailable` and sends nothing, because ZapFast keeps a locked
    chat's content out of every other screen (item 15's `Unavailable`, item 18's search); the bridge cannot see
    locks, so the check is here;
  - otherwise, on collection, a request number (its own `AtomicLong`, passed as `toULong()`; the core echoes it, and
    no other reader shares this flow) and `FfiCommand.ListChatShared(chat, request)`. The `Listed` answer for the
    newest request gives `Loaded`, `Failed` gives `Failed`, and no answer in 15 seconds (`SHARED_TIMEOUT`, for
    instance while the core's private-content gate holds it back) gives `Failed`; older answers are ignored;
  - each `Changed(chat)` for this chat sends a new request through `throttleLatest(2.seconds)` (five changes in a
    second send two requests), and the last `Loaded` stays shown until the new one comes (spec "Live").
- **`fun count(lists: SharedLists): SharedCount`**: the three sizes added; `more` when any flag is set ("500+").
- **`fun months(times: List<Long>, zone: ZoneId, now: Instant): List<MonthHeader>`**: for times newest first, one
  header per month at the index of its first item (`firstIndex`), newest first, with `year` set only for a month of
  an earlier year (spec "Media").
- **`fun carousel(lists: SharedLists): List<ChatMessage>`**: the first 10 of `media` (newest first).

### Logging

Each repository logs with `android.util.Log`, level info, its own tag (`Avatars`, `Contacts`, `Blocking`, `Shared`):
the action and its outcome's class name only, and counts ("avatars: 4 in flight, 12 queued"). No id, name, number,
About, URL, title, file name or path (spec "Logs", AC-26). The tests that check log lines run on Robolectric (already a
core:data test dependency) and read them with its `ShadowLog`; no logger interface is added.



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
| `android/core/bridge/main/.../core/bridge/CoreBridge.kt` | edited: the six new flows (`avatars`, `abouts`, `contactSaves`, `shared`, `blocklist`, `blockFailures`) and their doc comments |
| `android/core/bridge/main/.../core/bridge/RealCoreBridge.kt` | edited: the event arms, the resets beside `blocked`'s, `KnownChat`'s fields |
| `android/core/bridge/main/.../core/bridge/ContactMappers.kt` | new: the mappers from the new records and enums |
| `android/core/testing/main/.../core/testing/FakeCoreBridge.kt` | edited: the new flows |
| `android/core/testing/main/.../core/testing/FakeNumberRules.kt`, `FakeFileTimes.kt` | new |
| `android/core/data/main/.../core/data/contacts/AvatarRepository.kt`, `AvatarSettle.kt`, `FileTimes.kt` | new: "Photos" |
| `android/core/data/main/.../core/data/contacts/ContactRepository.kt`, `ContactOrder.kt`, `ContactResults.kt`, `Numbers.kt`, `NumberRules.kt` | new: "Contacts and numbers" |
| `android/core/data/main/.../core/data/contacts/NumberCheck.kt` (with `NumberCheckFactory`), `CheckRequests.kt`, `ChatStarter.kt`, `ContactSaver.kt` | new |
| `android/core/data/main/.../core/data/contacts/AboutRepository.kt`, `BlockRepository.kt`, `CommonGroups.kt`, `SharedRepository.kt` | new |
| `android/core/data/main/.../core/data/contacts/ContactQualifiers.kt` | new: `@AvatarDispatcher`, `@ContactDispatcher`, `@IoDispatcher` |
| `android/core/data/main/.../core/data/search/SearchResults.kt` (item 18) | edited: `saved` and `matchesWords` ("One contact list, one name match") |
| `android/core/testing/main/.../core/testing/` fakes | new: `FakeAvatarRepository`, `FakeContactRepository`, `FakeChatStarter`, `FakeContactSaver`, `FakeAboutRepository`, `FakeBlockRepository`, `FakeSharedRepository` for part 2 |
| `android/core/data/main/.../core/data/Throttle.kt` | new: `throttleLatest` |
| `android/core/data/main/.../core/data/link/LinkRouter.kt` (item 15) | edited: takes `CheckRequests` in place of its own `AtomicLong`; same behaviour |
| `android/core/data/main/.../core/data/DataModule.kt` | edited: `@Binds` for each interface; the three dispatchers; `NumberRules` to `UniffiNumberRules`, `FileTimes` to `RealFileTimes` |
| `android/feature/onboarding/test/.../link/PhoneNumberTest.kt` | edited: the `ONBOARDING_CODES` check |
| `android/core/model/test/.../core/model/ContactsTest.kt`, `CallingCodesTest.kt` | new |
| `android/core/model/test/.../core/model/ChatSearchTest.kt` | edited: the word-start cases |
| `android/core/bridge/test/.../core/bridge/RealCoreBridgeTest.kt` | edited: the new flows, their resets, `blocked` unchanged; its `FfiEvent.Blocked(listOf("b"))` (line 408) gets the new fields |
| `android/core/data/test/.../core/data/contacts/` | new: `AvatarRepositoryTest`, `AvatarSettleTest`, `ContactRepositoryTest`, `ContactOrderTest`, `ContactResultsTest`, `NumbersTest`, `NumberCheckTest`, `ChatStarterTest`, `ContactSaverTest`, `AboutRepositoryTest`, `BlockRepositoryTest`, `CommonGroupsTest`, `SharedRepositoryTest` |
| `android/core/data/test/.../core/data/ThrottleTest.kt` | new |
| `android/core/data/test/.../core/data/link/LinkRouterTest.kt` (item 15) | edited only where it builds the router (with a `CheckRequests`); its assertions stay the same |
| `android/core/data/test/.../core/data/search/SearchResultsTest.kt` (item 18) | edited: a word-start contact match added; its other assertions stay the same |
| `CLAUDE.md` | edited when built: the test counts in "Commands" |
| `docs/system-review/05-chat-info-groups-and-contacts.md`, `10-platform.md` | edited when built: the new bridge contract and repositories |
| `docs/changes/036-contacts-and-new-chat/build.md`, `docs/handover.md`, `docs/triage.md` | edited when built, as for every change |

Migrations: none. The core keeps photos and contacts as today; About is not stored.

### Order of work

1. **The fork pull request** ("Fork requirements"), merged in the fork; the submodule pointer moves in step 2's pull
   request.
2. **Model types** and `CallingCodes`, with their tests and the onboarding check; `ChatSearch.matchesWords` and
   `ranges`. These need no bridge change.
3. **Bridge and bridge flows, one checkpoint:** commands, events, records, `FfiKnownChat`'s fields, exported
   functions, `exposed`, the Rust tests; then the generated bindings, `RealCoreBridge`'s new arms (its `when
   (event)`, RealCoreBridge.kt 209-261, has no `else`, so the new variants stop it compiling until they are added),
   `ContactMappers`, `FakeCoreBridge`, `RealCoreBridgeTest`, and item 15's Kotlin and Rust tests that build
   `FfiKnownChat`. `blocked` and every existing reader of it stay as they are; the existing composer and chat list
   tests pass unchanged.
5. **Slice A data:** `AvatarRepository`, `AvatarSettle`, `FileTimes`.
6. **Slice B data:** `ContactRepository`, `ContactOrder`, `ContactResults`, `Numbers`, `NumberRules`, `CheckRequests`
   (and `LinkRouter` on it), `NumberCheck`, `ChatStarter`, `ContactSaver`, and item 18's `results(…)` on `saved`.
7. **Slice C data:** `AboutRepository`, `BlockRepository`, `CommonGroups`.
8. **Slice D data:** `SharedRepository` and its functions.
9. **System reviews 05 and 10** describe the new contract; "Decided while building" holds any departure.

Each step leaves `cargo test`, detekt and the unit tests passing. Nothing calls these repositories until part 2,
except item 18's search through `saved`.

### Risks

- **About through `get_user_info` for another person:** the request is the one the core makes for the owner's own
  About; it is not yet shown to answer for others, or for a privacy id. Noticed by the fork's hands-on check before
  the pointer moves: About for the test contact chat's person, on the owner's phone, in a debug build. If it answers
  nothing for everyone, the builder stops and asks the owner (the spec's line is then always left out).
- **The block list's new shape:** a reader of `Blocked`'s ids that also assumed "empty means none" keeps working,
  because `ids` is unchanged and `blocked` still reads it. Noticed by the composer and chat list tests, unchanged.
- **Media lists are large:** up to 500 photos and videos, each with its message record and inline thumbnail, cross
  the bridge in one event, and again on each reload; the size is not measured yet. Limited by the 2-second throttle
  and by sending a request only while the screen is open. Noticed by `SharedRepositoryTest` "five changes in a
  second send two requests", the Rust test with 500 items in each list, and the hands-on run in part 2, where the
  builder notes the event's size under "Decided while building".
- **The core's private-content gate:** while the core is recovering its private store (`!privacy_ready`), the block
  list, contacts, media lists and About do not reach the app. Block requests then end after 30 seconds as "Try
  again", About is left out, the media lists show their failure, and a save goes by its answer alone. Accepted:
  recovery is short and rare.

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
| AC-2 (data) | `AvatarSettleTest` (virtual time: a fast scroll then a stop asks only for the ids on screen after 300 ms); `AvatarRepositoryTest`: once per visit, a second visit asks again, at most 4 in flight, a slot freed by a fresh-file answer, a no-photo answer and by 15 seconds but not by a stale-file answer, the full request first within the 4, a new version for a rewritten file, a visit's unsent ids dropped when it ends; the core's 24-hour rule is the core's (`fetch_avatar`), not retested |
| AC-5 (data) | `ContactRepositoryTest`: only saved contacts, the owner left out, profile-name-only people left out; `ContactOrderTest`: Latin A to Z ignoring case and accents, letter headers, "#" with Devanagari and digit-first names after Z |
| AC-7 (data) | `ChatSearchTest` word-start and accent cases (the core's `search_matches` cases); `ContactResultsTest`: number digits with spaces, "+" and brackets, order kept |
| AC-8 (data) | `NumbersTest`: with "+", without it in the owner's country, a leading 0, the owner's country unknown, non-digits; `NumberCheckTest`: each `CheckState`, `Checking` at once, not connected with nothing sent and the check run once connected, the owner's own number gives `OnWhatsApp` |
| AC-9 (data) | `ChatStarterTest`: a chat in `known` (listed, archived) opens with no command; an unknown one gets `EnsureChat` under the contact's name; the owner's number opens the "You" chat; a locked chat gives `Unavailable`; a call before `known` arrives waits for it |
| AC-10 (data) | `NumberCheckTest` (virtual time): typed in parts, one request after 600 ms; a newer number ignores the older answer; `AlreadySaved` with the contact's name; 20 seconds with no answer |
| AC-11 (data) | `ContactSaverTest`: the command's full name, short name and switch under WhatsApp's id; saved by the answer and by a contacts change after the send; a name that was already the same does not count; refused; not connected before and during; 20 seconds then a late save on `lateSaves`; a second call while open sends nothing |
| AC-12 (data) | `CallingCodesTest`: `splitCode` for "442079460000" (44) and a code outside onboarding's list; the codes are prefix-free; `ownCountryCode` unknown |
| AC-13 (data) | `ContactSaverTest.editorNames` with `FakeNumberRules`; the Rust `editor_names_are_the_cores` |
| AC-16 (data) | `ChatStarterTest` and `CommonGroupsTest` for a person with no chat; the rows are part 2's |
| AC-17 (data) | `AboutRepositoryTest`: text, blank, none, not connected with nothing sent, 15 seconds, a late answer after the timeout ignored, nothing kept between calls; the fork's tests; Rust `the_core_answers_about_without_a_connection` |
| AC-18 (data) | `CommonGroupsTest`: 0, 1 and 4 groups, archived and locked kept, left dropped, a privacy-id member; `membersPreview` with the owner and more than three |
| AC-19 (data) | item 17's `ChatActionRepositoryTest` covers mute; contact info's rows are part 2's |
| AC-20 (data) | `BlockRepositoryTest`: `ensureRead` only when not known and not loading; sent, not connected, not known, busy, not allowed (the owner, a group, a broadcast list); changed; each failure; 30 seconds; a phone change reaches `state` with no outcome; `RealCoreBridgeTest`: `blocked` is the same set as before for each `Blocked` |
| AC-22 (data) | item 17's tests cover clear and delete; `SharedRepositoryTest`: a clear's `Changed` reloads to empty lists |
| AC-23 (data) | `SharedRepositoryTest`: newest request only, a failure, 15 seconds with no answer, a locked chat gives `Unavailable` with nothing sent, five changes in a second send two requests; `ThrottleTest`; `count` with "500+"; `months` across a year with `firstIndex`; `carousel` 10 |
| AC-24 | the Rust tests under "Bridge contract" |
| AC-26 (data) | `ContactsTest` (every `toString`); Rust `debug_hides_contact_fields`; each repository test checks its log lines with `ShadowLog` for no id, name or number |
| AC-27 (data) | `ContactRepositoryTest`: 2,000 contacts at once and one at a time give at most one list a second (virtual time); a removed contact leaves `saved` |
| AC-29 (data) | `ContactOrderTest`: two contacts with the same name both listed, ordered by id; a 120-character name sorted by its first letter |

AC-1, AC-3, AC-4, AC-6, AC-14, AC-15, AC-21, AC-25 and AC-28 are part 2's.

**Commands** (CLAUDE.md's table): the fork's checks ("Fork requirements"); the core build,
 `.\scripts\wsl-build-core.ps1`; the bridge,
`cargo fmt --all --check`, `cargo clippy --locked --all-targets -- -D warnings`, `cargo test --locked`; then module
first (`:core:model`, `:core:bridge`, `:core:testing`, `:core:data`, `:feature:onboarding`: compile, detekt, unit
tests), then `spotlessCheck detekt lint test verifyRoborazziDebug`. No phone test in part 1 beyond the About check
under "Risks".

**Hands-on:** part 1 changes nothing on screen. The fork's About check uses the test contact chat (its name and
number stay out of the repo).

### Part 2: the screens

**Status of part 2:** Draft. **EGM review of part 2:** not yet run. **Branch:** `feature/contacts-screens`, from
`main`, once part 1 and the part 2s of items 15, 17 and 18 have merged.

Checked against `main` at `9391caa` (the overhaul merged in PR 130; item 11 merged; item 13's bridge merged in PR
140) and the core at `f3e6f0b`. Part 1 is agreed and not yet built, so this part names its pieces as its agreed text
does ("Photos" to "Media, links and docs" above). Items 15, 17 and 18 are not built either: item 15's part 2 is not
written yet, and the part 2s of items 17 and 18 are open drafts ([PR
144](https://github.com/Mrunal-Shah7/whatsapp-expressive/pull/144), [PR
147](https://github.com/Mrunal-Shah7/whatsapp-expressive/pull/147)). This part uses the names those documents give
(item 15: the invite sheet, `LinkRouter`, the shell opening a chat over Chats; item 17: `ChatActionRepository`,
`ChatPanels`' mute, clear and delete dialogs, `ZapSubScreenBar`, the snackbar host; item 18: `ZapMenu`,
`ZapSearchField`, `StarredKey`, `open(chat, at)`, the conversation's overflow and in-chat search). Before this part
is built, it is checked again against each of them as merged, and any name that moved is corrected here first (part 2
question 9).

Folders:

| Short | Folder |
|---|---|
| `info/` | `android/feature/chatinfo/src/main/kotlin/com/xenostar/zapfast/feature/chatinfo/` |
| `chats/` | `android/feature/chats/src/main/kotlin/com/xenostar/zapfast/feature/chats/` |
| `conv/` | `android/feature/conversation/src/main/kotlin/com/xenostar/zapfast/feature/conversation/` |
| `onb/` | `android/feature/onboarding/src/main/kotlin/com/xenostar/zapfast/feature/onboarding/` |
| `ds/` | `android/core/designsystem/src/main/kotlin/com/xenostar/zapfast/core/designsystem/` |
| `shell/`, `app/` | `android/app/src/main/kotlin/com/xenostar/zapfast/shell/`, `…/zapfast/` |
| `data/`, `model/`, `testing/` | as in part 1 |

Tests are in the same module's `src/test/kotlin/`, same package path, on Robolectric as the chat list's
`ChatsScreenTest` and `ChatsScreenshotTest` are.

**Words of this part:** *the person* is the one whose contact info is open; *the form* is New contact and Edit
contact, one screen; *the menu* is the new-chat button's menu; *photo source* is `LocalAvatars` below.

#### What is on `main` today

| Place | Today | What this part needs |
|---|---|---|
| `ShapeAvatar` (`ds/component/ShapeAvatar.kt` 53) | Draws `image` (a `Painter`, which no caller passes), else initials, else `person`; a hero takes `heroShapeFor(chatId)` | The person's photo from the photo source, with the fade, and a fixed Cookie9 for contact info |
| Its callers | `ChatRow.kt` 102, `TopBar.kt` 129, `ConversationScreen.kt` 724 and 775, `SegmentedRows.kt` 41, `PickerParts.kt` 67 and 110, `ReactionsSheet.kt` 94; none passes `image` | Unchanged calls; each list asks for its photos ("Asking for photos") |
| `MainShell` (`shell/MainShell.kt`) | Keys `ConversationKey`, `MediaViewerKey`, `ForwardKey`, `MessageInfoKey` (68-96); `open(chat)` (116-125); `openViewer` only over its own conversation (128-132); the nav bar while the top is a `TopLevelKey` (285) | Four new keys, the menu's place, the viewer over contact info and the media screen |
| `ChatsScreen` (`chats/ChatsScreen.kt` 110-200) | `ZapLargeTitleBar` and a `LazyColumn` of rows; no button | The new-chat button and its menu |
| `TopBar.TitleRow` (`conv/TopBar.kt` 114-160) | Back, the avatar and the title column; nothing in it is tappable | The header tap in a 1:1 chat |
| `NotWritableLine` (`conv/Composer.kt` 170-193) | "You blocked this contact." (`conv_blocked_line`) centred, no button | An Unblock text button at its end |
| `conv_refused_blocked` (`conversation/src/main/res/values/strings.xml` 92) | "You blocked this contact. Unblock them on your phone to send." | "You blocked this contact. Unblock them to send." |
| `Span` (`model/markup/Markup.kt` 30) and `markupText` (`ds/component/MarkupText.kt` 30) | A mention is `mention = true` with no id; it is drawn SemiBold in the accent and takes no tap | The mention's token on the span, and a tap |
| `Country` (`onb/link/Country.kt`) | The onboarding country list with 9 `country_` strings in onboarding's `strings.xml` | Shared with New contact ("Country list") |
| `:feature:chatinfo` | Only `build.gradle.kts`, without the Hilt plugin | Contact info, the full photo view and the media screen |
| `ZapButtonGroup` (`ds/expressive/ButtonGroup.kt` 39) | A connected group of toggle options, one selected | Used as it is for the media tabs; actions need their own group |
| `SegmentedRows` (`ds/expressive/SegmentedRows.kt` 31) | Segmented rows that take no tap | Rows that take taps need their own component |

#### Files that change

Module paths (`app/`, `core/`, `feature/`) are under `android/`; `docs/` is at the repository root.

| File | Change |
|---|---|
| `ds/component/Avatars.kt` | new: `LocalAvatars` and its interfaces ("The photo source") |
| `ds/component/ShapeAvatar.kt` | edited: reads the photo source when `image` is null; the fade; `heroShape: HeroShape? = null` |
| `ds/component/AvatarRequests.kt` | new: `AvatarRequests(listState, idsOf)` and `AvatarRequests(ids)` ("Asking for photos") |
| `android/core/designsystem/build.gradle.kts` | edited: `implementation(libs.coil.compose)` |
| `ds/expressive/FabMenu.kt` | new: `ZapFabMenu` on M3E `FloatingActionButtonMenu` and `ToggleFloatingActionButton` |
| `ds/expressive/SegmentedActions.kt` | new: `ZapSegmentedAction` on M3E `SegmentedListItem` (a row that takes a tap) |
| `ds/expressive/ActionGroup.kt` | new: `ZapActionGroup`, a connected group of action buttons that select nothing |
| `ds/expressive/Carousel.kt` | new: `ZapCarousel` on M3E `HorizontalMultiBrowseCarousel` |
| `ds/component/FastScroller.kt` | new: `ZapFastScroller` |
| `ds/component/ChatDialogs.kt` | new: item 17's mute, clear and delete dialogs, moved from `chats/ChatPanels.kt` (part 2 question 1) |
| `ds/country/Countries.kt` | new: `Country`, `COUNTRIES`, `OTHER_COUNTRY`, moved from `onb/link/Country.kt` (part 2 question 8) |
| `android/core/designsystem/src/main/res/values/strings.xml` | edited: the moved dialog and country strings, renamed `ds_…`; `ds_close_menu` |
| `android/core/designsystem/tools/fetch-assets.mjs` | edited: `add_comment person_add cleaning_services chevron_right` where not vendored yet; `ZapIcons.kt` regenerated |
| `ds/component/MarkupText.kt` | edited: `onMention: ((String) -> Unit)?`, a `LinkAnnotation.Clickable` on each mention span |
| `model/markup/Markup.kt` | edited: `Span.mentionUser: String? = null`, set where `mention = true` (330) |
| `data/contacts/PersonRepository.kt` | new: one person's facts for contact info ("The person") |
| `data/DataModule.kt` | edited: `@Binds` for `PersonRepository` |
| `testing/FakePersonRepository.kt` | new |
| `app/MainActivity.kt` | edited: provides `LocalAvatars` around `MainShell` |
| `app/AvatarsFromRepository.kt` | new: the app's photo source over part 1's `AvatarRepository` |
| `shell/MainShell.kt` | edited: the keys, `openNewChat`, `openNewContact`, `openJoin`, `openContactInfo`, `openMedia`, `openPhoto`, `pendingSearch`; `openViewer` over contact info and the media screen; the nav bar and the button |
| `chats/ChatsScreen.kt` | edited: the new-chat button and its menu; `ChatsRoute` gains `onNewChat`, `onNewContact`, `onJoin` |
| `chats/ChatPanels.kt` | edited: calls the moved dialogs |
| `chats/newchat/NewChatViewModel.kt`, `NewChatScreen.kt`, `NewChatRows.kt`, `NewChatUiState.kt` | new: New chat |
| `chats/contact/ContactFormViewModel.kt`, `ContactFormScreen.kt`, `ContactFormUiState.kt` | new: New contact and Edit contact |
| `chats/join/JoinDialog.kt`, `JoinState.kt` | new: Join via invite link |
| `android/feature/chats/src/main/res/values/strings.xml` | edited: this part's chat-side words |
| `android/feature/chatinfo/build.gradle.kts` | edited: the Hilt plugin and the dependencies `:feature:chats` has |
| `info/ContactInfoViewModel.kt`, `ContactInfoScreen.kt`, `ContactInfoUiState.kt`, `ContactInfoRows.kt` | new: contact info |
| `info/photo/PhotoViewScreen.kt` | new: the full photo view |
| `info/shared/SharedViewModel.kt`, `SharedScreen.kt`, `SharedTabs.kt` | new: Media, links and docs |
| `android/feature/chatinfo/src/main/res/values/strings.xml` | new: contact info's and the media screen's words |
| `conv/TopBar.kt` | edited: the header tap |
| `conv/Composer.kt` | edited: the Unblock button on the blocked line |
| `conv/ConversationViewModel.kt`, `conv/ComposerController.kt` | edited: `unblock()`; the refused send's words; `pendingSearch` |
| `conv/BubbleContent.kt` | edited: mention taps |
| `conv/ConversationScreen.kt` | edited: `ConversationRoute` gains `onOpenContactInfo` and `pendingSearch`; each list asks for its photos |
| `android/feature/conversation/src/main/res/values/strings.xml` | edited: `conv_refused_blocked`, `conv_unblock`, `conv_contact_info` |
| `onb/link/*.kt`, onboarding's `strings.xml` | edited: read the moved country list; the 9 strings removed |
| `app/src/debug/kotlin/com/xenostar/zapfast/sample/SamplePages.kt` | edited: sample pages for the new screens |
| tests | see "Proof of part 2" |
| `docs/design/DESIGN.md` | edited when built: §8 names the new components; §11's ChatsFab, NewChat, NewContact, ContactInfo and MediaDocs lines as spec "Concerns" says; §15 rows 14, 16, 23, 26 and 27 marked built |
| `docs/system-review/02-chat-list-and-organization.md`, `03-conversation.md`, `10-bridge.md` | edited when built: the screens, the header tap, mention taps, the photo source |
| `CLAUDE.md` | edited when built: the test and image counts |

#### The photo source (`ds/component/Avatars.kt`)

The design system cannot see `core:data` (TRD §6.2), and ten places draw avatars. So `ShapeAvatar` reads photos from
a composition local the app fills, and every caller gets photos without a new argument (part 2 question 2).

```kotlin
/** A photo on disk and its version; a new version reloads it. */
@Immutable data class AvatarPicture(val path: String, val version: Long) { override fun toString() = "AvatarPicture" }

@Stable interface Avatars {
    /** The small photo for [id], or null; read in composition, so a new photo recomposes only that avatar. */
    @Composable fun small(id: String): AvatarPicture?
    @Composable fun full(id: String): AvatarPicture?
    /** One screen visit (part 1's `AvatarVisit`); closed when the screen leaves. */
    fun visit(): AvatarVisitHandle
    fun requestFull(id: String)
}
interface AvatarVisitHandle {
    fun shown(ids: Set<String>, scrolling: Boolean)
    fun close()
}
val LocalAvatars = staticCompositionLocalOf<Avatars> { NoAvatars } // NoAvatars: no photos, visits do nothing
```

- **`ShapeAvatar`:** when `image` is null, `LocalAvatars.current.small(chatId)`; with a picture, Coil's `AsyncImage`
  with `model = ImageRequest.Builder(context).data(File(path)).memoryCacheKey("$path@$version")`, cropped, under the
  initials, faded in from alpha 0 over `ZapSpeed.Fast` (`zapEffects` spec) once loaded, at once under reduced motion
  (`LocalZapMotion.reduced`). The initials stay drawn under the photo until it has loaded, so a failed load shows
  initials (spec "Initials"). Size and shape never change. `heroShape` overrides `heroShapeFor(chatId)` when set.
- **`AvatarsFromRepository`** (`app/`), `@Inject constructor(repo: AvatarRepository)`: `small(id)` collects
  `repo.photos` with `collectAsStateWithLifecycle()` and reads one id through `remember(id) { derivedStateOf {…} }`;
  `full` the same over `fullPhotos`; `visit()` makes part 1's `AvatarVisit` and a handle whose `shown` feeds two
  `MutableStateFlow`s (`visible`, `scrolling`) into part 1's `settled(visible, scrolling)`, collected in a
  `CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)` that `close()` cancels, passing each set to
  `AvatarVisit.request`; `requestFull` calls `repo.requestFull`.
- **`MainActivity`** wraps `MainShell()` (inside `OnboardingHost`'s `main`) in `CompositionLocalProvider(LocalAvatars
  provides avatars)`, `avatars` injected. Screenshot tests, previews and `SamplePages` get `NoAvatars`, or a
  `FakeAvatars` (`testing/`) that maps ids to test images from `src/test/resources`, never a real photo (spec
  "Logs").
- **The own-avatar chip:** item 18 drew no chip in the search bar (its spec question 1), so there is none to fill.
- **Notifications** are not touched (spec "What will not change").

#### Asking for photos (`ds/component/AvatarRequests.kt`)

- **`@Composable fun AvatarRequests(state: LazyListState, idsOf: (LazyListItemInfo) -> List<String>)`:**
  `DisposableEffect(Unit)` opens `LocalAvatars.current.visit()` and closes it on dispose (the screen leaving ends the
  visit, part 1). A `LaunchedEffect` collects `snapshotFlow { state.layoutInfo.visibleItemsInfo.flatMap(idsOf).toSet()
  to state.isScrollInProgress }` and calls `shown` with each pair. The same overload exists for `LazyGridState`.
  `idsOf` reads the item's `key` (every list here keys its items by id or by a key that holds it).
- **`@Composable fun AvatarRequests(ids: Set<String>)`** for avatars outside a list (the conversation's header,
  contact info's hero, message info's header): `shown(ids, scrolling = false)`.
- **Where:** the chat list (`ChatsScreen`, keys are chat ids), the conversation (its list: group senders' ids; the
  header: the chat id), New chat, groups in common, item 15's share sheet and `PickerParts`, item 18's search results,
  item 11's forward list, message info and the reactions sheet. Item 17's selection draws its check over the same
  row, so the chat list's request covers it. Each is one line beside the list; a list that holds no avatars is left
  alone.

#### The shell (`shell/MainShell.kt`)

- **Keys:** `data object NewChatKey : ShellKey`; `data class ContactFormKey(val form: FormOpen, val opening: Int) :
  ShellKey` with `sealed interface FormOpen { data class New(val first: String = "", val number: String? = null);
  data class Edit(val person: String) }` (`toString`s hide names and numbers); `data class ContactInfoKey(val person:
  String, val chat: ChatId?, val opening: Int)` (`chat`: the conversation it was opened from, or null); `data class
  ChatMediaKey(val chat: ChatId)`; `data class PhotoKey(val person: String, val name: String)` (`toString`
  "PhotoKey"). All use `fromTheSide`, except `PhotoKey`, which uses `throughEachOther` as `MediaViewerKey` does.
- **`openNewChat()`** pushes `NewChatKey` when the top is `ChatsKey`. **`openNewContact(form: FormOpen.New)`**
  pushes `ContactFormKey(form, ++openings)` when the top is `ChatsKey`, `NewChatKey` or a `ContactInfoKey`, or a
  conversation (item 20's "Add contact"). **`openEditContact(person)`** pushes it over a `ContactInfoKey` of that
  person. **The Join dialog** is not a key: it is shown over Chats or New chat by their own state ("Join via invite
  link").
- **`openContactInfo(person: String)`** pushes `ContactInfoKey(person, chat, ++openings)` when the top is a
  `ConversationKey` (`chat` is its chat) or a `ContactInfoKey` (from a group in common's member line, which this part
  does not add, so in practice only the conversation).
- **`open(chat)`** (item 18's `open(chat, at)`) also pops `NewChatKey`, `ContactFormKey`, `ContactInfoKey`,
  `ChatMediaKey` and `PhotoKey` before it pushes, because they all sit above the one conversation the stack keeps. So
  a contact tapped in New chat replaces New chat with the chat, and back returns to Chats (spec: "A tap on a contact
  opens that person's chat"). From contact info, **Message** calls `back()` when the key's `chat` is the person's
  chat (spec "goes back to it"), else `open(personChat)`, which replaces the conversation under contact info.
- **`openMedia(chat)`** pushes `ChatMediaKey(chat)` over a `ContactInfoKey`. **`openPhoto(person, name)`** pushes
  `PhotoKey` over a `ContactInfoKey`.
- **`openViewer(request)`** also opens when the top is a `ContactInfoKey` or `ChatMediaKey` whose chat is
  `request.chat` (the carousel and the media tab), so the viewer opens over the screen it was tapped on; `closeViewer`
  is unchanged.
- **`pendingSearch: StateFlow<ChatId?>`** and **`takeSearch()`**: contact info's **Search** pops back to the
  conversation (`back()` when `chat` is the person's chat, else `open(personChat)`) and sets `pendingSearch` to that
  chat; the conversation route starts item 18's in-chat search when it sees its own chat there, then calls
  `takeSearch()` (part 2 question 3). **Starred messages** calls item 18's `openStarred(chat)` after the same pop.
- **The nav bar** shows only while the top is a `TopLevelKey` (and, with item 17, not while selecting), so it is
  hidden on every new screen. **The new-chat button** is drawn by `ChatsScreen`, so it is gone with Chats.
- **Slots:** `MainShell` gains `newChat: @Composable (NewChatExits) -> Unit`, `contactForm: @Composable
  (ContactFormKey, FormExits) -> Unit`, `contactInfo: @Composable (ContactInfoKey, InfoExits) -> Unit`, `media:
  @Composable (ChatMediaKey, MediaExits) -> Unit` and `photo: @Composable (PhotoKey, () -> Unit) -> Unit`, each with
  its route as the default, as item 18's slots do. `NewChatExits(onBack, onOpenChat: (ChatId) -> Unit,
  onNewContact, onSnackbar)`, `FormExits(onBack, onSaved: (ChatId?, String) -> Unit)` (`ChatId` null after an edit,
  which returns to contact info), `InfoExits(onBack, onMessage, onSearch, onStarred, onMedia, onPhoto, onEdit,
  onAddContact: (FormOpen.New) -> Unit, onOpenChat: (ChatId) -> Unit, onViewer: (ViewerRequest) -> Unit, onLeftChat)`
  (`onLeftChat`: a delete was confirmed, so the stack goes back to Chats with `select(ChatsKey)`), `MediaExits(onBack,
  onViewer, onOpenAt: (MessageRef) -> Unit)`. `ConversationExits` gains `onOpenContactInfo: (String) -> Unit`,
  `pendingSearch` and `onSearchTaken`.
- **Saved snackbar:** "{full name} saved" shows on the next screen (spec). The shell holds `notice:
  StateFlow<String?>`; `FormExits.onSaved` sets it and opens the chat (New) or pops (Edit); the conversation's and
  contact info's snackbar hosts show it once and call `takeNotice()`.
- **Class doc:** the stack rule becomes: Chats, then optionally item 17's Archived, item 18's search or Starred, or
  New chat or the form; then one conversation and what sits over it: the viewer, forward, message info, a chat's
  Starred screen, or contact info, over which the form, the media screen, the photo view or the viewer may sit.

#### The new-chat button (`chats/ChatsScreen.kt`, `ds/expressive/FabMenu.kt`)

- **`ZapFabMenu(expanded: Boolean, onToggle: (Boolean) -> Unit, items: List<FabMenuItem>, modifier)`**, `class
  FabMenuItem(icon: ZapIcon, label: String, onClick: () -> Unit)`: M3E `FloatingActionButtonMenu` with a
  `ToggleFloatingActionButton` (Medium, 80 dp, `add_comment`, spoken by the caller's label; open: 64 dp `primary`
  with `close`, spoken "Close menu"), and one `FloatingActionButtonMenuItem` per item, `primaryContainer`, 56 dp, from
  the button upward in list order. Behind it, while open, a full-screen `surface` scrim at 82 % alpha that takes taps
  and closes the menu. `BackHandler(expanded)` closes it. The menu is `semantics { role = Role.DropdownList }` and
  its items `traversalIndex` in order, so TalkBack reads it as a menu of three items, New chat first (spec).
- **On Chats:** placed at the bottom end, `padding(end = 16.dp, bottom = bottomPadding + 16.dp)` (`bottomPadding`
  is the nav bar's room the shell already passes); shown when `!selecting` (item 17) and Chats is the top (item 18's
  search is its own key, so the button goes with Chats). Items: New chat (`chat`), New contact (`person_add`), Join
  via invite link (`link`). A tap closes the menu and calls `onNewChat`, `onNewContact` or opens the Join dialog.
  `rememberSaveable` keeps `expanded` across rotation; it closes when Chats leaves the top.
- **The chat list's bottom room** grows by the button's 80 dp plus 16 dp, so the last row is not under it.

#### New chat (`chats/newchat/`)

**`NewChatViewModel`** (`@HiltViewModel`) over `ContactRepository`, `NumberCheckFactory`, `ChatStarter`,
`NumberRules`, `LinkRepository` (`ownNumber`), `ConversationRepository` (`ownIds`) and `Locale`
(`LocaleProvider`, as `ChatsViewModel` takes its zone), on `@ChatsDispatcher`:

- **State** (`NewChatUiState`): `count: Int`, `own: OwnRow?` (null while the core does not know the owner's number),
  `sections: List<ContactSection>`, `letters: List<String>`, `query: String`, `searching: Boolean`, `results:
  List<ResultRow>`, `message: MessageRow?`, `empty: NewChatEmpty?`, `join: JoinState?`. `ResultRow(contact,
  ranges: List<IntRange>)`; `MessageRow(number: String, digits: String, check: CheckState)`; `enum NewChatEmpty {
  NoContacts, NoResults }`. Every `toString` hides names and numbers.
- **Lists:** `sections(saved, locale)` and `letters(sections)` from part 1, rebuilt on `saved` (already throttled to
  once a second by part 1). The subtitle counts `saved.size`.
- **Search:** `query` is `rememberSaveable` in the screen and passed with `setQuery`; the view model keeps it in a
  `SavedStateHandle` too, so rotation keeps it (AC-28). Results are `contactResults(saved, query)` with
  `ChatSearch.ranges(name, query)`; the top rows and the fast scroller hide while `query` is not blank.
- **The "Message" row:** `readNumber(query, ownCode, rules)` gives digits or null. When it gives digits and no
  result's number has those digits, and the digits are not the owner's, `message = MessageRow(formatPhone(digits),
  digits, check.state)`; a query that is the owner's number puts the own row at the top instead. One `NumberCheck`
  (`factory.create(viewModelScope)`) per screen; the row's tap calls `check.checkNow(digits)`, and a new query calls
  `check.input(null)`, so the row starts idle for each number. `OnWhatsApp(chat)` and `AlreadySaved(chat, _)` from a
  tap open the chat through `ChatStarter.open(chat, number)`; `StartResult.Unavailable` shows "This chat isn't
  available" (item 15's words) as a snackbar.
- **A contact's tap:** `ChatStarter.open(ChatId(contact.id), contact.name)`, then `onOpenChat`. A second tap while
  one is opening does nothing (`opening` flag).
- **Empty:** `NoContacts` when `saved` is empty and the query is blank; `NoResults` when the query is not blank and
  there are no results and no `message` row.

**`NewChatScreen`:**

- **Top bar:** `ZapSubScreenBar` (item 17) with back, the title "New chat", the subtitle (`plurals`:
  "{n} contacts", "1 contact", "No contacts") and a `search` `ZapIconButton` (spoken "Search contacts"). Search
  swaps the bar, with the cross-fade item 18's in-chat search bar uses, for a 48 dp back button (spoken "Close
  search") and item 18's `ZapSearchField(container = true)` with "Search name or number" and its clear button; back
  or clearing an empty field returns to the title (spec, DESIGN §15 row 23). The field takes focus and the keyboard
  opens.
- **List:** one `LazyColumn` keyed by id: the top rows (two `ZapSegmentedAction`s, 40 dp `primary` icon circles,
  "New contact" and "Join via invite link"), the own row (`ShapeAvatar` of the owner's phone id, "You", "Message
  yourself"), then "Contacts on WhatsApp" (`titleSmall`, `primary`), then per section a letter header
  (`labelLarge`, `semantics { heading() }`) and its 68 dp rows (48 dp `ShapeAvatar`, name in `bodyLarge`, number in
  `bodyMedium onSurfaceVariant`; one line each, two at 200 % text, cut with "…"). While searching: the "Message" row
  first, then the results with the matched ranges bold `primary` (item 18's `highlight`).
- **The "Message" row:** `chat` icon, "Message {number}"; `Checking` swaps the icon for `ZapLoadingIndicator` (24 dp)
  and reads "Checking…"; `NotOnWhatsApp` reads "This number isn't on WhatsApp" in `error`; `CouldNotCheck` reads
  "Couldn't check this number. Try again." and a tap tries again; `NotConnected` reads "Connect to WhatsApp to
  message a number". The row is a live region.
- **The fast scroller** (`ZapFastScroller(letters, onLetter: (String) -> Unit, modifier)`, `ds/component/`): a
  column of `labelSmall` letters at the end edge, vertically centred, hidden while searching; a tap or drag maps the
  pointer's y to a letter; each change plays `SegmentTick` and calls `onLetter`, which scrolls the list to that
  letter's header index (`animateScrollToItem` under normal motion, `scrollToItem` under reduced); a 56 dp
  `primaryContainer` bubble with the letter shows beside the pointer while pressed. `clearAndSetSemantics {}` hides it
  from TalkBack (the headers are headings).
- **Rows' spoken text:** "{name}, {number}" (spec "Accessibility"); a row with no number reads the name.
- **Empty:** `EmptyState` with "No contacts on WhatsApp yet" and "Contacts you save on your phone or here appear in
  this list."; `NoResults` "No results for “{query}”".
- **Photos:** `AvatarRequests(listState) { listOfNotNull(it.key as? String) }` (rows keyed by contact id; headers
  keyed `"h:" + letter`, which holds no id the photo source knows, so it asks nothing).
- **Live:** the list's keys keep the scroll position as part 1's throttled list changes (Compose keeps the first
  visible key).

#### Join via invite link (`chats/join/`)

- **`JoinState(text: String, error: Boolean)`** in `NewChatUiState.join` and in `ChatsUiState.join` (both open it);
  `openJoin()`, `setJoinText`, `paste(clip: String?)`, `closeJoin()`, `next()` in each view model, through one
  shared `JoinController` class in `chats/join/` that both own.
- **The dialog** (`JoinDialog`): `AlertDialog` "Join a group" with an `OutlinedTextField` "Invite link" whose
  trailing `TextButton` "Paste" (spoken "Paste link") reads `LocalClipboard` only when tapped (spec AC-14); the
  buttons "Cancel" and "Next". Next is enabled when `LinkParser.inviteCode(text)` (item 15's, through
  `LinkRouter`'s data side: `JoinController` gets `InviteCodes`, a `fun interface InviteCodes { fun code(text:
  String): InviteCode? }` bound in `DataModule` to item 15's parser) finds a code in the text, links with text
  around them included. Text that is not blank and has no code shows "This isn't a group invite link" under the
  field; an empty field shows nothing.
- **Next** closes the dialog and calls item 15's `LinkRouter.open(link)` with the text as typed, which shows item
  15's invite sheet over the shell (plan 030, "Part 2"). The shell's link handling is item 15's; this part adds
  nothing there.

#### The form (`chats/contact/`): New contact and Edit contact

**`ContactFormViewModel`** (`@AssistedInject`, `Factory.create(form: FormOpen)`) over `ContactRepository`,
`NumberCheckFactory`, `ContactSaver`, `NumberRules`, `ConversationRepository` (`contacts`, for Edit) and
`ChatStarter`:

- **State** (`ContactFormUiState`): `editing: Boolean`, `first`, `last`, `country: Country?`, `otherCode: String`,
  `phone: String`, `check: CheckState`, `sync: Boolean`, `saving: Boolean`, `error: FormError?`, `canSave: Boolean`,
  `discardDialog: Boolean`. `enum FormError { NotSaved, NotConfirmed, NotConnected }`. Fields are in the
  `SavedStateHandle` (AC-28).
- **New:** `country` starts at the country whose code is `ownCode` in `COUNTRIES` ("Country list"), else null
  (spec AC-12); `sync = true`. `FormOpen.New(first, number)` (item 20's card, contact info's Add to contacts) fills
  First name and, through `splitCode(digits)`, Country and Phone. Each change of country or phone calls
  `check.input(readNumber("+" + code + phone digits, null, rules))`, where `code` is the country's, or `otherCode`
  for "Other code…", and null when no country is chosen (no check, `Idle`).
- **Paste:** a Phone value that starts with "+" is split by `splitCode(digits)`: Country becomes that code's country
  when it is in the list, else "Other code…" with the code; Phone keeps the rest (spec "Country", AC-12).
- **The check line** shows `check` (spec words, below); `canSave = first.isNotBlank() && (check is OnWhatsApp || check
  is AlreadySaved) && !saving`.
- **Save:** `saving = true`; `saver.save(chat, first, last, sync)` with `chat` from the check state; then:
  - `Saved`: `ChatStarter.open(chat, fullName)`, then `onSaved(chat, fullName)`; the shell shows "{full name} saved"
    on the chat (spec);
  - `NotSaved`: `error = NotSaved`; `NotConfirmed`: `error = NotConfirmed`; `NotConnected`: `error = NotConnected`;
    `AlreadySaving`: nothing; `saving = false` on each.
  - `saver.lateSaves`: when it emits this form's chat while the form is open with `NotConfirmed`, the form goes on as
    `Saved` (spec "No answer in 20 seconds").
- **Edit** (`FormOpen.Edit(person)`): `editing = true`; First and Last from `saver.editorNames(contact)`; Country
  and Phone shown read-only from the person's number (a privacy id shows no number row); no check line;
  `canSave = first.isNotBlank() && !saving`; `sync = false` (spec question 6). Save sends `saver.save(ChatId(person),
  …)`; `Saved` calls `onSaved(null, fullName)`, which pops to contact info, where the new name already shows.
- **Leaving:** back or close with any field typed (New: any of the four not blank; Edit: First or Last changed)
  sets `discardDialog`; "Discard" leaves, "Keep editing" closes it.

**`ContactFormScreen`:** close (`close`, spoken "Close") and "New contact" or "Edit contact"; a 132 dp
`ZapHero(HeroShape.Clover4, tertiaryContainer)` with `person`; `OutlinedTextField`s First name, Last name; a
Country field (`ExposedDropdownMenuBox` with "India +91" style entries and "Other code…", which then shows a 1-to-3
digit code field) beside Phone (`KeyboardType.Phone`); the check line; a `ZapSegmentedAction`-styled switch row
"Sync to phone" (`Switch`, `ToggleOn`/`ToggleOff` haptics) and its card (`surfaceContainer`, radius 24) with the
on or off words; and `ZapButton(Filled, Large)` "Save contact" at the bottom with `imePadding()`, showing
`ZapLoadingIndicator` in place of its label while saving. The form error shows under the button in `error`.

- **The check line words:** `Idle` nothing; `Checking` "Checking…" with a 16 dp `ZapLoadingIndicator`;
  `OnWhatsApp` "This number is on WhatsApp" with a 28 dp `ZapHero(Cookie6, tertiary)` holding `check`;
  `NotOnWhatsApp` "This number isn't on WhatsApp" in `error`, and the Phone field `isError`; `CouldNotCheck`
  "Couldn't check this number." with a `TextButton` "Try again" (`check.checkNow`); `NotConnected` "Connect to
  WhatsApp to check this number"; `AlreadySaved(_, name)` "Already in your contacts as {name}". The line is a polite
  live region (AC-28).
- **The form errors:** "Couldn't save this contact. Try again."; "Couldn't confirm the save. Check New chat before
  trying again."; "Connect to WhatsApp to save this contact".

#### The person (`data/contacts/PersonRepository.kt`)

Contact info needs facts that only the bridge holds, and a feature module never sees the bridge. So part 2 adds one
repository beside part 1's, built only from part 1's and item 15's flows:

```kotlin
data class PersonFacts(
    val id: String, val name: String, val saved: Boolean, val number: String?, // number formatted; null for a privacy id
    val own: Boolean, val chat: KnownChat?, val mutedUntilMs: Long?, val groups: List<KnownChat>,
) // toString: saved, own, hasChat, groups.size

interface PersonRepository { fun person(id: String, locale: Locale): Flow<PersonFacts> }
```

`DefaultPersonRepository(bridge, chats: ChatRepository)`: `combine(bridge.contacts, bridge.ownIds, bridge.known,
chats.chat(ChatId(id)))` (item 17's `chat(id)`) on `Dispatchers.Default`: `name` by `Names(contacts, ownIds, you,
unknown).display(id)` with the strings passed in by the view model through `person(...)`'s caller (`Names`'
constructor takes them); `saved` when the contact's `fullName` is not blank; `number` `formatPhone` of the digits for
an `@s.whatsapp.net` id; `chat` from `known` (null when there is none); `mutedUntilMs` from the summary;
`groups` = part 1's `commonGroups(id, known, locale)`. `FakePersonRepository` is fed by the test.

#### Contact info (`info/`)

**`ContactInfoViewModel`** (`@AssistedInject`, `Factory.create(person: String, from: ChatId?)`) over
`PersonRepository`, `AboutRepository`, `BlockRepository`, `SharedRepository`, `ChatActionRepository` (item 17),
`ChatStarter`, `ConversationRepository` (`contacts`, `ownIds`, for the members' names) and `Clock`/`ZoneProvider`:

- **State** (`ContactInfoUiState`): `name`, `saved`, `number: String?`, `about: String?`, `aboutExpanded`,
  `hasChat`, `media: MediaRowUi`, `carousel: List<CarouselItem>`, `groups: List<GroupRowUi>`, `mute: MuteUi`,
  `block: BlockRowUi`, `dialog: InfoDialog?`, `notice: InfoNotice?`. `MediaRowUi(count: String?, empty: Boolean)`
  (`count` "214" or "500+"); `GroupRowUi(id, name, members: String)`; `MuteUi { On; Until(text); Always }`;
  `BlockRowUi(blocked: Boolean, checking: Boolean, busy: Boolean, firstName: String)`; `InfoDialog { Mute; Unmute;
  Block; Clear; Delete }`. `toString`s hide names, numbers and About.
- **About:** `aboutRepository.about(person)` once, in `init` (spec "asked once each time contact info opens"); a
  rotation keeps the view model, so it is not asked again. Null leaves the line out.
- **Block list:** `blocks.ensureRead()` in `init`. The row: `checking` while `!state.known` (disabled, "Checking…");
  `blocked = person in state.ids`; `busy` while this view model's request is open.
- **Block:** the row's tap when not blocked opens `Block`; its "Block" calls `blocks.setBlocked(person, true)`.
  Unblock calls `setBlocked(person, false)` at once. `NotConnected` → notice "Connect to WhatsApp to block or unblock
  contacts."; `Busy` and `NotKnown` → nothing; `NotAllowed` cannot happen (the row is only on a person, not the
  owner). `outcomes`: `Changed` → "{first name} blocked" or "{first name} unblocked"; `Failed` → "Couldn't change this
  contact's block. Try again, or use WhatsApp on your phone.". The first name is `Names.member(person)` cut to 20
  characters plus "…" (spec "The first name").
- **Media:** `shared.lists(chat)` only when `hasChat`; `Loaded` gives `count(lists)` and `carousel(lists)`;
  `Unavailable` (a locked chat, owner, part 1) and `Failed` leave the row with no count and no carousel, and a tap
  does nothing for `Unavailable`; `Loading` shows the row with no count. Nothing in any tab: "No media, links or
  docs", not tappable.
- **Groups in common:** `facts.groups` mapped with `membersPreview(members, ownIds, names)` into "You, Ada, Ben and 3
  others" (`plurals` `info_members_others`, and the joining words from strings, so right-to-left languages order
  them). A tap: `ChatStarter.open(group.id, group.name)`; `Unavailable` (locked) shows "This chat isn't available".
- **Notifications:** `mutedUntilMs` null or past → On; `0` → "Muted" (`Always`); otherwise "Muted until {day time}"
  through the chat list's existing `MuteFormats` (spec 032's words). Tap when On → the moved mute dialog, calling
  `actions.mute(listOf(chat), choice)`; when muted → `Unmute`, calling `actions.mute(listOf(chat), null)`.
  `ActionResult.NotConnected` → "Connect to WhatsApp to mute this chat" (item 17's words, moved with the dialogs).
- **Clear, Delete:** the moved dialogs; Clear calls `actions.clear(chat)`, Delete `actions.delete(listOf(summary))`.
  `actions.outcomes` `Failed` for this chat shows item 17's failure words. Delete is done when `facts.chat` turns
  null after the confirm: `onLeftChat()` (spec "returns to the chat list"). Clear: the media row empties when the
  shared lists reload (spec).
- **Message:** `ChatStarter.open(chat or ChatId(person), name)`; `Open` → `onMessage`; `Unavailable` → "This chat
  isn't available".
- **Copy number:** `ClipboardManager.setPrimaryClip` through `LocalClipboard` in the screen; the snackbar "Number
  copied" only below API 33, where the system shows no copy notice (spec).
- **Live:** every value comes from flows, so a rename, photo, block, mute or new media updates in place; a contact
  removed on the phone turns `saved` false (spec).

**`ContactInfoScreen`** (`LazyColumn`, `contentPadding` for the bars):

- **Top bar:** a plain `TopAppBar` with back; `edit` (spoken "Edit contact") when `saved`, else `person_add`
  (spoken "Add to contacts"); the overflow `MoreVert` (spoken "More options") opening item 18's `ZapMenu` with "Copy
  number" when `number != null`. With no number and not saved, the overflow is not drawn.
- **Hero:** `ShapeAvatar(person, name, 148.dp, hero = true, heroShape = HeroShape.Cookie9, motion =
  AvatarMotion.Breathe, modifier = Modifier.sharedAvatar("avatar-$person"))` (DESIGN ContactInfo's slow scale; still
  under reduced motion, which `ShapeAvatar` already does). Tappable (spoken "View photo") only while
  `LocalAvatars.current.small(person) != null`; a tap calls `onPhoto`. `AvatarRequests(setOf(person))`.
- **Name** `headlineMedium`, two lines then "…"; "Not in your contacts" in `bodyMedium onSurfaceVariant` when not
  saved; **number** `bodyLarge`; **About** `bodyMedium`, plain `Text` (no links), `maxLines = 3` unless expanded,
  with a "more" `TextButton` when it overflows (`onTextLayout.hasVisualOverflow`).
- **Actions:** `ZapActionGroup` (`ds/expressive/ActionGroup.kt`: M3E `ButtonGroup` of `FilledTonalButton`s, 72 dp,
  `surfaceContainerHigh`, `primary` icons over `labelLarge`, labels stacking under icons at 200 % text and staying in
  one row) with Message (`chat`) and, when `hasChat`, Search (`search`).
- **Media row:** a `ZapSegmentedAction` "Media, links and docs" with the count and `chevron_right` at its end, or "No
  media, links or docs" with nothing; under it, when the carousel is not empty, `ZapCarousel` (M3E
  `HorizontalMultiBrowseCarousel`, 120 dp preferred item width, 140 dp tall, item corners 20 dp) with each item's
  preview (`BlurredPreview`, then `AsyncImage(File(path))` for a downloaded photo, `MediaStateBadge` for videos), a
  tap calling `onViewer(ViewerRequest(chat, id, single = false, startMs = 0))`. Each item reads "Photo, 12
  November" or "Video, 34 seconds, 12 November".
- **Starred messages:** `ZapSegmentedAction` with `star`, when `hasChat`.
- **Groups in common:** a header ("{n} groups in common", plurals), then `ZapSegmentedAction`s with a 40 dp
  `ShapeAvatar` of the group, its name and the members line; `AvatarRequests(listState)` covers them.
- **Notifications:** one `ZapSegmentedAction` (`notifications`) with the mute text at its end, when `hasChat`.
- **Danger group:** `ZapSegmentedAction`s in `error`: Block or Unblock {first name} (`block`; disabled with
  "Checking…" as its supporting text while checking; a 24 dp `ZapLoadingIndicator` at its end while busy), and,
  when `hasChat`, Clear chat (`cleaning_services`) and Delete chat (`delete`).
- **Dialogs:** Block: `AlertDialog` "Block {first name}?" with the spec's body and "Cancel" / "Block" (`error`);
  Unmute: "Unmute notifications?" with "Cancel" / "Unmute"; Mute, Clear, Delete: the moved dialogs.
- **Snackbars:** a `SnackbarHost` at the bottom shows each `notice` once; failures play `Reject`, a block or unblock
  `Confirm`.

#### The full photo view (`info/photo/PhotoViewScreen.kt`)

- A `Box` on a black backdrop (`Color.Black`, as the viewer's), the back button and the name (`titleLarge`, white)
  at the top. The photo: `LocalAvatars.current.full(person) ?: small(person)`, in `AsyncImage` clipped to
  `HeroShape.Cookie9.toShape()`, `fillMaxWidth()` and square, centred, `sharedAvatar("avatar-$person")` from the
  hero; under reduced motion the key's `throughEachOther` fade alone (part of `sharedAvatar`).
- `LaunchedEffect(person) { avatars.requestFull(person) }` once per opening.
- **Closing:** back, system back, or a downward drag past 120 dp (`draggable(Vertical)`, the photo following the
  finger and snapping back on a shorter drag).

#### Media, links and docs (`info/shared/`)

**`SharedViewModel`** (`@AssistedInject`, `Factory.create(chat)`) over `SharedRepository`, `ChatRepository`
(the chat's name), `MediaRepository` (downloads, for docs), `FileOpener`, `Clock` and `ZoneProvider`:

- **State:** `title`, `tab: SharedTab` (`Media`, `Links`, `Docs`; in the `SavedStateHandle`), `state: SharedState`,
  `mediaSections: List<MonthSection<MediaTile>>`, `links: List<MonthSection<LinkRowUi>>`, `docs:
  List<MonthSection<DocRowUi>>`, each with `more: Boolean` per tab. `MonthSection(header: String, items)` built with
  part 1's `months(times, zone, now)`: "November", or "October 2025" for an earlier year (`DateTimeFormatter` with
  `"LLLL"` or `"LLLL yyyy"`, device locale).
- **Tiles:** `MediaTile(id, kind, preview, path, seconds, starred, timeMs)`; `starred` from the message once item 18
  carries the star (spec). **Link rows:** `host` (`URI(url).host` without "www.", the URL when it has none), `url`,
  date. **Doc rows:** `name` (`fileName` or the type's word), `detail` ("2.4 MB · PDF", from `sizeBytes` and the
  MIME's extension in upper case), date, `download` state from `MediaRepository.states`.
- **Opening:** a tile → `onViewer(ViewerRequest(chat, id, single = false, startMs = 0))` (spec 019 album paging);
  a link → `LocalUriHandler.openUri(url)` in the screen, as the conversation opens links (ConversationScreen.kt 267);
  a link's long press → `onOpenAt(MessageRef(chat, messageId))` (item 18's `open(chat, at)`); a doc → downloaded:
  `fileOpener.open(path, mime, fileName)` with the conversation's handover words for `Handover` failures; not
  downloaded: `media.download(key, manual = true)`, its progress on the row, and it opens when done while the
  screen is open.

**`SharedScreen`:** `ZapSubScreenBar` with back and the chat's name; `ZapButtonGroup(count = 3)` with "Media",
"Links" and "Docs" under it; the tab's content in `AnimatedContent` with a `ZapSpeed.Fast` cross-fade (none under
reduced motion).

- **Media:** `LazyVerticalGrid(GridCells.Fixed(3))`, 4 dp gaps, month headers spanning the row (`labelLarge`,
  `heading()`); tiles square, 6 dp corners, a section's outer corners 20 dp (first row's top, last row's bottom);
  `BlurredPreview`, then `AsyncImage(File(path))` for a downloaded photo; a duration badge ("0:34", `labelSmall` on a
  `scrim` pill) on videos and GIFs; a `star` in `onPrimary` at the top end when starred.
- **Links:** rows: host `titleMedium`, the address `bodySmall` one line, the date `labelSmall`; `combinedClickable`.
- **Docs:** item 13's `DocumentRow(name, detail, icon, badge)` (`ds/component/DocumentRow.kt` 36) with the date.
- **Empty:** `EmptyState` "No media", "No links", "No docs". **More:** the last item is "Showing the newest 500.
  Older items are in the chat." (`bodySmall`, centred).
- **Position:** each tab's `LazyGridState`/`LazyListState` is `rememberSaveable` per tab, so switching tabs and
  rotating keep the position (AC-28); a reload keeps it through stable keys (message ids).

#### The conversation (`conv/`)

- **The header tap:** in `TitleRow`, the avatar and the title column become one `clickable` (spoken "Contact info",
  `Role.Button`) when the chat is a direct chat (`ChatKind.Direct`) that is not the owner's own ("You") chat; a tap
  calls `onOpenContactInfo(chatId)`. Groups, broadcast lists and the "You" chat stay not tappable (spec "The
  header", question 7). The avatar keeps `sharedAvatar("avatar-$chatId")`, so it moves to contact info's hero on the
  shared X axis (`fromTheSide`); under reduced motion only the fade.
- **Mention taps:** `Span.mentionUser` carries the token after "@"; `markupText(…, onMention = { user -> … })` puts a
  `LinkAnnotation.Clickable("mention", linkInteractionListener = { onMention(user) })` on each mention span when
  `tappable`. `BubbleContent` maps the token to the message's `MentionRef.id` (Message.kt 102); the owner's ids and
  the `@all` token open nothing; any other id calls `onOpenContactInfo(id)`, a saved contact or not, so a stranger is
  named by `Names.display` (their number, or "Unknown" for a privacy id, spec "Rules and edge cases"). The span keeps
  its look; the tap target grows to 48 dp tall through the line height.
- **Unblock on the blocked line:** `NotWritableLine(Writable.Blocked)` becomes a `Row`: the line's text, then a
  `TextButton` "Unblock" (spoken "Unblock contact"), which calls `viewModel.unblock()`: `blocks.setBlocked(chat,
  false)` with the same notices as contact info ("Connect to WhatsApp to block or unblock contacts.", the refused
  words, "{first name} unblocked"). While busy the button shows a 20 dp `ZapLoadingIndicator`. When the list drops
  the chat, `writable` turns `Yes` and the composer returns (spec 018's existing flow).
- **The refused send's words:** `conv_refused_blocked` becomes "You blocked this contact. Unblock them to send."
- **Search from contact info:** `ConversationRoute` collects `pendingSearch`; for its own chat while on top it calls
  item 18's `startSearch()` (the overflow's Search action) and `onSearchTaken()`.

#### The moved pieces (part 2 questions 1 and 8)

- **Item 17's dialogs** (`ChatPanels.kt`'s mute, clear and delete `AlertDialog`s and their strings) move to
  `ds/component/ChatDialogs.kt` as `MuteDialog(onMute: (MuteFor) -> Unit, onDismiss)`, `ClearChatDialog(name,
  onClear, onDismiss)` and `DeleteChatDialog(name, count, onDelete, onDismiss)`, with the strings renamed `ds_mute_…`,
  `ds_clear_…`, `ds_delete_…`; the words do not change. So do the not-connected and failure notice words for mute,
  clear and delete that `ChatNotices` maps (`ds_notice_…`). `ChatPanels` and `ChatNotices` call them; Chats looks and
  reads the same, which its screenshot tests show (unchanged images).
- **The country list:** `Country`, `COUNTRIES`, `OTHER_COUNTRY` and `phoneDigits`/`otherCode` move to
  `ds/country/Countries.kt` with the 9 strings renamed `ds_country_…`; onboarding imports them; part 1's
  `PhoneNumberTest` assertion against `ONBOARDING_CODES` moves with them to `core:designsystem`'s tests
  (`CountriesTest`). Onboarding's screenshots are unchanged.

#### Words

Every text below is a string resource; plurals where a count is shown. Chats side (`chats_` and `newchat_`,
`contact_form_`, `join_`): "New chat", "New contact", "Join via invite link", "Close menu", "{n} contacts" / "1
contact" / "No contacts", "Search contacts", "Search name or number", "Close search", "You", "Message yourself",
"Contacts on WhatsApp", "Message {number}", "Checking…", "This number isn't on WhatsApp", "Couldn't check this number.
Try again.", "Connect to WhatsApp to message a number", "No contacts on WhatsApp yet", "Contacts you save on your phone
or here appear in this list.", "No results for “{query}”", "This chat isn't available" (item 15's, reused), "Join a
group", "Invite link", "Paste", "Paste link", "Cancel", "Next", "This isn't a group invite link", "Edit contact",
"Close", "First name", "Last name", "Country", "Phone", "Other code…", "This number is on WhatsApp", "Couldn't check
this number.", "Try again", "Connect to WhatsApp to check this number", "Already in your contacts as {name}", "Sync to
phone", "Saves to your WhatsApp contacts and syncs with your phone.", "Saves to your WhatsApp contacts on this account
only.", "Save contact", "{full name} saved", "Couldn't save this contact. Try again.", "Couldn't confirm the save.
Check New chat before trying again.", "Connect to WhatsApp to save this contact", "Discard this contact?", "Keep
editing", "Discard".

Contact info side (`info_`, `shared_`): "Contact info", "Edit contact", "Add to contacts", "More options", "Copy
number", "Number copied", "View photo", "Not in your contacts", "more", "Message", "Search", "Media, links and docs",
"500+", "No media, links or docs", "Starred messages", "{n} groups in common" / "1 group in common", "You, {names} and
{n} others" (with "and {name}" and the plain list forms), "Notifications", "On", "Muted", "Muted until {time}",
"Unmute notifications?", "Unmute", "Block {first name}", "Unblock {first name}", "Block {first name}?", "Blocked
contacts can't call you or send you messages. This also blocks them on your phone.", "Block", "{first name} blocked",
"{first name} unblocked", "Connect to WhatsApp to block or unblock contacts.", "Couldn't change this contact's block.
Try again, or use WhatsApp on your phone.", "Connect to WhatsApp to mute this chat" (moved, item 17's), "Clear chat",
"Delete chat", "Media", "Links", "Docs", "{month}", "{month} {year}", "Photo, {date}", "Video, {seconds} seconds,
{date}", "No media", "No links", "No docs", "Showing the newest 500. Older items are in the chat.".

Conversation side: "Contact info", "Unblock", "Unblock contact", "You blocked this contact. Unblock them to send."

#### Order of work

1. **Design system:** the photo source and `ShapeAvatar`'s fade and `heroShape`, `AvatarRequests`, `ZapFabMenu`,
   `ZapSegmentedAction`, `ZapActionGroup`, `ZapCarousel`, `ZapFastScroller`, the moved dialogs and country list, the
   icons, the mention tap in `markupText` and `Span.mentionUser`; each with its tests and screenshots. Chats and
   onboarding still look the same.
2. **`PersonRepository`, `AvatarsFromRepository`, `InviteCodes`,** their fakes and tests.
3. **Photos everywhere:** `LocalAvatars` in `MainActivity` and `AvatarRequests` beside each list in "Asking for
   photos".
4. **The shell:** the keys, the open functions, `pendingSearch`, the notice, the viewer rule; `MainShellTest`.
5. **Chats:** the button and its menu, the Join dialog; **New chat**; **the form**.
6. **Contact info,** the photo view, **the media screen;** `:feature:chatinfo`'s build file.
7. **The conversation:** the header tap, mention taps, Unblock and the refused words, `pendingSearch`.
8. **Docs:** DESIGN §8, §11 and §15 lines, system reviews 02, 03 and 10, `CLAUDE.md`'s counts; then the hands-on
   run.

Each step leaves `.\gradlew assembleDebug testDebugUnitTest verifyRoborazziDebug spotlessCheck detekt lint`
passing.

#### Risks of part 2

- **A composition local for photos:** a screen that forgets `AvatarRequests` shows initials forever, which a test
  cannot see by itself. Limited by "Asking for photos" listing every list and by `AvatarCoverageTest` (below), which
  renders each listed screen with a recording `FakeAvatars` and checks that a visit asked for its ids.
- **Moving item 17's dialogs and the country list:** a rename could break their screens. Limited by unchanged
  screenshots in Chats and onboarding and their existing tests.
- **Many photos at once:** Coil decodes each small photo; part 1 limits requests to 4 at once and only for settled
  avatars, and Coil's memory cache keys by version, so a scroll back does not decode again.
- **The header tap and the shared avatar** run over step 3a's top bar and step 3b's transitions: the hero must not
  jump when the avatar has no photo and gets one mid-transition. Limited by the photo fading in the avatar's own
  bounds and by a screenshot of the transition's middle frame (`ContactInfoTransitionTest`).
- **Item 15, 17 and 18 names moving** before this is built: checked again first (part 2 question 9).
- **Blocking, saving, clearing and deleting change the real account:** the hands-on run follows spec AC-25 and the
  intent's question 10 exactly.

#### Proof of part 2

| AC | Checked by |
|---|---|
| AC-1 | `ShapeAvatarTest`: photo, no photo, load failure (initials), fade under normal and reduced motion, size unchanged; screenshots of every listed screen with `FakeAvatars` holding test images, light and dark; `AvatarCoverageTest` (each listed screen asks for its ids) |
| AC-2 (screen half) | `AvatarRequestsTest`: a fling then stop asks once after 300 ms for the settled rows; a second composition of the same visit asks nothing new; dispose closes the visit |
| AC-3 | `PhotoViewScreenTest`: hero tappable only with a photo; the small photo until the full; back and a 120 dp drag close; screenshot `PhotoView` |
| AC-4 | `ChatsFabTest`: shown on Chats, gone in selection, gone on other tabs and under search; the menu's order and TalkBack's three items; scrim, back and close; screenshots `ChatsFab` (closed, open) light, dark, right to left |
| AC-5 | `NewChatViewModelTest` (counts, sections, own row, empty words); screenshots `NewChat` (0, 1, 214 contacts; Latin, Devanagari, digit names) |
| AC-6 | `FastScrollerTest`: tap and drag jump to each header, `SegmentTick` per change, the bubble, hidden while searching, cleared semantics |
| AC-7, AC-8 | `NewChatViewModelTest` on `FakeContactRepository`, `FakeNumberRules` and the fake check: each search, each "Message" row state, own number, unknown country |
| AC-10, AC-11, AC-12, AC-13 | `ContactFormViewModelTest`: each check state's words after the pause, an older answer ignored, Save's enabled states, each `SaveOutcome`, the late save, sync on and off reaching `FakeContactSaver`, Edit's names and switch; `ContactFormScreenTest`: paste of "+44 20 7946 0000" and of an unlisted code, empty Country, the discard dialog; screenshots `NewContact`, `EditContact` |
| AC-14 | `JoinDialogTest`: Paste reads the clipboard only on tap; Next only for a group link; the error words; Next calls `LinkRouter.open` |
| AC-15 | `TopBarTest`: header tap in a 1:1 only; `MentionTapTest`: contact, stranger, privacy id named "Unknown", owner and `@all` open nothing, in a 1:1 and a group |
| AC-16, AC-17, AC-18, AC-19, AC-20, AC-22, AC-27 (screen halves) | `ContactInfoViewModelTest` on the fakes: rows per kind of person, About once and late, groups and members lines, mute values and dialogs, every block state and notice, clear and delete outcomes, live updates; `ContactInfoScreenTest`: Copy number, Message, Search sets `pendingSearch`, Starred, media row taps; screenshots `ContactInfo` (saved, not saved, privacy id, no chat, blocked, checking), light, dark, 200 % text, right to left |
| AC-21 | `BlockedLineTest`: the line with Unblock; unblock brings the composer back on `FakeBlockRepository`; `ComposerControllerTest`'s refused-send assertions with the new words |
| AC-23 | `SharedViewModelTest`: tabs, months with years, the 500 footer, five changes in a second giving one reload with position kept; `SharedScreenTest`: tile, link, long press, doc download then open; screenshots `MediaDocs` per tab and empty |
| AC-25 | The hands-on run below |
| AC-28 | `NewChatScreenTest`, `ContactFormScreenTest`, `SharedScreenTest` with `StateRestorationTester`: query, form, tab and scroll kept; spoken labels by `onNodeWithContentDescription`; the check line's live region; TalkBack on the phone in the hands-on run |
| AC-29 | `NewChatViewModelTest` (duplicates, number and privacy id as one row); screenshot with a 120-character name |

Screenshots use DESIGN §12 sample data and test images in `src/test/resources`; no real photo, About, name or
number (spec "Logs"). `CLAUDE.md`'s image count grows by the new images.

**Hands-on (AC-25, intent question 10):** contact info, photos, About, media and groups in common on the test
contact chat (its name and number stay out of the repo); New chat and Message a number on the owner's own number;
save and rename only a number the owner names, with sync off and then on, the name put back; block and unblock only
a number the owner names, unblocked at the end; clear and delete only a test chat made for the run; each change
checked on the primary phone. The run's notes go in `docs/runs/` without names or numbers.

#### Rejected alternatives, part 2

- **Passing `image` into every `ShapeAvatar` call:** ten call sites, each needing the repository through its view
  model; a forgotten one shows initials. The composition local reaches them all.
- **One visit for the whole app:** spec says "once per screen visit"; a whole-app visit would never ask again after
  a photo changed on the phone.
- **Contact info in `:feature:chats`:** the module already holds the list, New chat and the form; `:feature:chatinfo`
  exists for this (TRD §6.2) and item 22's group info joins it.
- **Copying item 17's dialogs into `:feature:chatinfo`:** two copies of the same words and layout would drift.
- **A `ContactInfo` view model reading the bridge's flows through several existing repositories:** none of them holds
  `known` or the contacts map together; `PersonRepository` is one small join over them.
- **A sheet for Join via invite link:** the spec asks for a dialog with one field.
- **The phone's own photo picker or a new-contact intent:** the spec saves through WhatsApp; item 20 keeps the
  phone's form until it moves to this one.

### Rejected alternatives

- **A Kotlin copy of the core's number rule and name split:** two copies would drift; the bridge exports the core's
  own, as item 15 does for links.
- **Keeping About on `Contact`:** the spec keeps it off the device; a field would invite caching.
- **Replacing `CoreBridge.blocked` with the new state:** its readers ("Bridge flows") would change for no new
  behaviour; the new state sits beside it.
- **Telling a save from `Event::Info` and `Event::Error` texts:** the owner chose the typed event (spec question 5).
- **Asking for every photo at start:** one request per chat on every start; the settle rule asks only for what is
  seen.
- **Item 12's album command for the media tab:** it pages photos and videos only; the info panel's list has docs and
  links with their 500 limits (spec "Bridge", slice D).
- **One shared request counter for media lists too:** `ChatShared` has one reader, so its own counter is enough.

## Concerns

- **Overlaps** (2026-12-22): items 15, 16 and 18 each edit `KnownChat` or `ChatSearch`; this plan only adds fields and
  functions beside theirs, and moves item 18's contact results onto `saved` and `matchesWords` ("One contact list,
  one name match"); item 18's documents are not edited here. Item 20's contact cards open the
  phone's own new-contact form for now (item 20, intent question 3), not this item's New contact; part 2's New
  contact takes a name and number so item 20 can move to it later. Item 17's mute, clear and delete are reused as they
  are. Item 22 reuses `SharedRepository` for group info. Item 28 owns the owner's own About.
- **Fork pull requests:** items 18, 20 and this item each make one; CLAUDE.md asks for one pointer move per item.
  When two are built with no merge between them, the owner may move the pointer once for both, and says so under
  "Decided while building".
- **Part 2 overlaps** (2026-12-25): part 2 moves item 17's mute, clear and delete dialogs and the onboarding country
  list into the design system, adds a photo source every avatar reads, and adds keys and open functions to the shell
  that items 17 and 18 also edit; it uses item 15's invite sheet for Join via invite link, which item 15's part 2 (not
  written yet) adds. Each is checked against those items as merged before building (part 2 question 9).

## Questions for the owner

1. **EGM review of this plan:** run (owner, 2026-12-22); the result is in the header.

### Part 2 questions

1. **Item 17's dialogs:** contact info needs item 17's mute, clear and delete dialogs, which live in `:feature:chats`, and no feature module may depend on another. Recommendation: move them and their words to `ds/component/ChatDialogs.kt`, with the words unchanged, so both screens use one copy. **Answer (owner, 2026-12-25):** yes; the owner asked for every open suggestion to be taken.
2. **Photos everywhere:** ten places draw avatars and the design system can't see the data layer. Recommendation: a composition local (`LocalAvatars`) that the app fills and `ShapeAvatar` reads, plus one `AvatarRequests` line beside each list, so no caller changes its arguments. **Answer (owner, 2026-12-25):** yes; the owner asked for every open suggestion to be taken.
3. **Search from contact info:** Recommendation: Search goes back to the person's chat and starts item 18's in-chat search there, through a one-time `pendingSearch` in the shell, as item 18's `pendingJump` works. **Answer (owner, 2026-12-25):** yes; the owner asked for every open suggestion to be taken.
4. **Join via invite link:** the dialog hands the link to item 15's invite sheet, whose part 2 isn't written yet. Recommendation: build Join after item 15's part 2 merges; if this part is built first, leave the menu's third item out until then and say so under "Decided while building". **Answer (owner, 2026-12-25):** yes; the owner asked for every open suggestion to be taken.
5. **Contact info's data:** contact info needs the known-chat list, contacts and the chat summary together, which only the bridge holds. Recommendation: one small `PersonRepository` that joins them, so the view model stays off the bridge. **Answer (owner, 2026-12-25):** yes; the owner asked for every open suggestion to be taken.
6. **Where the screens live:** Recommendation: contact info, the full photo view and the media screen in `:feature:chatinfo` (it exists for this, and item 22's group info joins it); New chat, the form and the Join dialog in `:feature:chats`, beside the button that opens them. **Answer (owner, 2026-12-25):** yes; the owner asked for every open suggestion to be taken.
7. **Mention taps:** Recommendation: a tap on any @mention opens that person's contact info, saved or not; a mention of you or of @all opens nothing. **Answer (owner, 2026-12-25):** yes; the owner asked for every open suggestion to be taken.
8. **Country list:** New contact needs onboarding's country list. Recommendation: move it and its 9 words to the design system (`ds_country_…`), so onboarding and New contact share one list. **Answer (owner, 2026-12-25):** yes; the owner asked for every open suggestion to be taken.
9. **Other items' names:** items 15, 17 and 18 aren't built and their part 2s are drafts. Recommendation: this part uses their names as their documents give them, and is checked again against each as merged before building; a moved name is fixed here first. **Answer (owner, 2026-12-25):** yes; the owner asked for every open suggestion to be taken.
10. **EGM review of part 2:** Recommendation: run it (owner's standing rule, 2026-12-25). **Answer (owner, 2026-12-25):** yes; the owner asked for every open suggestion to be taken.

## Decided while building

None.
