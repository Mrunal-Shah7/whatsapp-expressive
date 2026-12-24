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
- **Part 2, outline below, detailed after steps 3a and 3b merge:** the screens, view models, strings, navigation and
  hands-on runs. It goes back to the owner for agreement before it is built.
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
  with the refused send's new words, "You blocked this contact. Unblock them to send."
- **Strings, screenshots and UI tests** for every word and AC above, against DESIGN ChatsFab, NewChat, NewContact,
  ContactInfo and MediaDocs (light, dark, right to left, 200 % text); DESIGN §11's lines for these screens updated as
  spec "Concerns" says; the hands-on runs of AC-25.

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

## Questions for the owner

1. **EGM review of this plan:** run (owner, 2026-12-22); the result is in the header.

## Decided while building

None.
