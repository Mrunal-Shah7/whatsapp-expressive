# Plan: settings screens

**Status:** Agreed (owner, 2026-12-24)
**Triage:** [TR-072](../../triage.md) · **Spec:** [spec.md](spec.md) · **Branch:** `feature/settings-data` from
`main`; part 2 on `feature/settings-screens` (see "Two parts")
**EGM review:** plan 2026-12-24: 11 blocker, 47 major, 30 nit; 82 fixed, 0 contested, 0 escalated, 6 declined

<!-- Status becomes: Agreed (engineer, YYYY-MM-DD) | Building | Built | Merged (PR n) | Dropped: reason.
     EGM review becomes the result line written by the egm-gate skill, or: skipped (role, YYYY-MM-DD): reason.
     It must be one of those two before the status is Agreed.
     No file changes before Agreed. Ready when someone else could build from this alone, without making a choice. -->

## Detailed Implementation Plan

### Two parts

Like items 13 to 25, this plan holds only what the UI overhaul does not touch (CLAUDE.md, the cycle, rule 10). The
screens use the overhaul's segmented groups, list rows and top bars, so they wait for it.

- **Part 1, this plan:** the fork pull request (kept chats, `WipeLocalData`, another number, `RemoveProfilePicture`,
  typed answers for profile changes and unlink, the primary phone's Keep chats archived), the bridge's new commands,
  events, start settings and functions, the core's log file, the model types, the bridge flows, the ZapFast setting
  stores, and the repositories behind every slice: profile (A), appearance (B), notification previews and quick
  replies (C), storage, auto-download and history (D), linked device, kept chats and the wipe (E), the proxy (F),
  and diagnostics and the licences list (G). It also changes earlier items' pieces that today clear the account's
  data on a logout ("Earlier items' code"). Part 1 adds no screen. What the owner can see once it is built is under
  "Before part 2": chats are kept at a logout.
- **Part 2, outline below, detailed after the overhaul:** `:feature:settings` (the Settings list and its search,
  Profile, Chats & appearance, Notifications, Quick replies, Storage & data, Linked device, Network, Diagnostics,
  About), "Device unlinked" and View chats, the avatar chip and the "You" header, the strings on those screens, the
  `errors` notice's posting, and the hands-on runs. It goes back to the owner before it is built.
- **When building starts:** after the UI overhaul is done (steps 3a to 3c), in the owner's own Claude Code session;
  nothing is built in this environment (owner, 2026-12-22). The whole of part 1 waits for items 12 to 27. Slice E
  with the fork change may be built first (spec "Slices"); it needs items 6, 10, 15, 19, 23 and 25 only, and "Earlier
  items' code" then applies only to the items already merged.

**Words used here.** As in the spec: **the core** is the fork's `core/zapfast` (submodule, at `f3e6f0b`); fork paths
are in `core/zapfast/src/`; `worker.rs` is `backend/worker.rs`, and a bare line number is in `worker.rs`. **The
desktop** is the fork's own desktop app. **Kept
chats** is an archive with no link. **A logout** is any end of the link (the primary phone removes ZapFast, or
Unlink here). **A wipe** is `WipeLocalData`. `main/` is `src/main/kotlin/com/xenostar/zapfast/<module path>/`;
`test/` is `src/test/kotlin/...` in the same module.

### What part 1 needs from earlier items

If one of them is not merged when building starts, the builder stops and asks the owner, except where a bullet gives
a fallback.

- **Item 6** (changes 006, 007): `ConnectionController` and `LinkedStore` (unchanged: a logout still clears the
  linked flag, so the service runs only while on screen); the Link screen's flow, which part 1 changes in one place
  ("Before part 2").
- **Item 10** (change 018): `Writable` and `writable()` (`data/Writable.kt`), and `ComposerRepository.send`.
- **Item 12** (change 019): `AutoDownload.allows(kind, sizeBytes, network)` (`data/media/AutoDownload.kt`),
  `MediaRepository`'s use of it and `FileHandover`; item 14's (029) `Voice` and `Audio` media kinds in the same rules.
- **Item 13** (change 028): the crop editor's square mode, as item 22 (037) uses it; part 1 needs only its output,
  a `Bitmap`.
- **Item 15** (change 030): `ShortcutPublisher` and its clean-up on unlink; `ShareIntake` and `LinkRouter`, for the
  read-only rule.
- **Item 16** (change 031): `MessageNotifications` (its `redacted` public version), `NotificationPoster`, the
  channels' ids, and its clean-up on `LoggedOut`.
- **Item 19** (change 034): `GiphyKeyStore` and its `GiphySecret` (`KeystoreSecretStore(File(noBackupFilesDir,
  "giphy"), …)`), the pattern the proxy password copies; `ExpressionsCleaner`.
- **Item 21** (change 036): `AvatarRepository` for the owner's own photo.
- **Item 23** (change 038): `DeviceSecurity.hasScreenLock()`, `Authenticator`, and the `lockedChats` reset in the
  bridge's `onLink`.
- **Item 25** (change 040): `QuickReplies` (`presets`) and the call pieces that clear on unlink.
- **Item 27** (change 043): nothing of its app code is used (the core ends a running export at a logout). Its plan empties `cacheDir/export/` at every start and per export, so
  the diagnostics zip lives in its own folder, `cacheDir/diagnostics/` (owner, 2026-12-24, item 27's question 2).
  The file provider is the existing one (`${applicationId}.media`, `media_paths.xml`, change 019), whichever of
  items 27 and 28 is built first.
- **Item 29** (change 045, spec accepted): its crash files in `filesDir/logs/`. If item 29 is not built, the zip
  has none.

### What the fork does today (checked at `f3e6f0b`)

- **Logout:** `E::LoggedOut` (`worker.rs` 4528) calls `on_logged_out` (4979). It stops the chat export, ends calls,
  bumps the generations and sessions, runs `stop_bot()` (3703, so `client` becomes `None`), runs
  `self.archive.clear()` (`archive.rs` 3086: every table, `meta` with `me_pn` and `me_name`, `drafts`, `outbox`,
  favorites), deletes `session.db`, the avatar and media caches, resets about forty fields, emits empty `Chats`,
  `Drafts` and `Outbox`, sets `LoggedOut` and calls `start_bot()`, which starts pairing at once.
- **Pairing:** `E::PairSuccess` (4399) calls `remember_identity` (4956), which writes the new `me_pn` and `me_lid`
  into the archive's `meta` before the first `Connected`. The worker sends itself `Command::Relink` (2760, 4396) when
  pairing drops or its codes run out; `Command::PairWithPhone` (9285) starts pairing by number.
- **`Command::Unlink`** (9323): `client.logout()`, logging a failed deregistration; with no client,
  `on_logged_out()` directly. The app learns nothing about whether the phone confirmed.
- **The archive's key** is kept by the app's `KeystoreSecretStore` through the bridge's `BridgeStore` (keyring), under
  a name taken from the archive's folder (`archive_key_identity(path)`, `encryption.rs` 124), so a new archive in the
  same folder makes a new key under the same name. `forget_archive_key(identity)` (113) deletes it; its doc says
  never to call it while the archive exists.
- **`StartOverArchive`** is handled only before the archive opens (`run`, 997), for an unreadable archive, and is not
  exposed to the app (`map.rs` 251).
- **Profile:** `SetProfile` (`set_profile`, 4907) and `SetProfilePicture` (8183) answer only with `Event::Error`
  strings, some holding the library's error text; success comes back as `ProfileSaved` and a new `Event::Me`.
- **Keep chats archived:** read at start (`archive.unarchive_chats()`, 1054) and on
  `UnarchiveChatsSettingUpdate` (4865) into `phone_unarchive_chats`; no event carries it.
- **Proxy:** `proxy::Proxy::parse` gives the user-facing messages; `proxy::configure` sets the global setting;
  `SetProxy` configures and restarts the bot. The worker logs the proxy's redacted address at info (3399).
- **Sends while not connected** are queued in the outbox and sent at the next connection.
- **The desktop** (`src/app.rs`, the fork's own GTK app, built by the fork's CI on every pull request) matches
  `Refusal` exhaustively (5809) and shows the pairing QR again after a logout.

### Fork requirements

One fork pull request on `Mrunal-Shah7/zapfast`, branch `android-core`, made by the owner from their computer
(CLAUDE.md: core changes go in the fork's clone by pull request). It is this item's only fork change. It is cut after
the fork pull requests of earlier items that have merged when this item is built ("Concerns"). This repository moves
its submodule pointer once, in the bridge pull request. The fork's checks are its CI on a pull request to
`android-core` (which builds the desktop too) plus CLAUDE.md's `cargo test --locked --no-default-features --features
core` in `core/zapfast`.

1. **A logout keeps local data.**
   - `on_logged_out` keeps everything it does today except the account-data steps, which move to a new
     **`fn forget_account(&mut self)`**, called only by the wipe (requirement 3). The steps that move: the
     `archive.clear()` call; deleting the avatar and media cache folders; resetting `me_pn`, `me_lid`, `me_name`,
     `me_about`, `lid_to_pn`, `contacts`, `favorite_chats` and `phone_unarchive_chats`; and the empty `Chats`,
     `Drafts` and `Outbox` events. Everything else stays in `on_logged_out`, including `stop_chat_export()`, ending
     calls, `stop_bot()` (so `client` is `None` afterwards), the generation and session bumps, the pairing fields,
     the privacy and link-preview resets, and deleting `session.db` with its `-wal`, `-shm` and `-journal`.
   - The final `start_bot()` goes, unless the archive has no `me_pn` (nothing to keep), in which case the logout
     ends as today with pairing.
   - **The outbox rule:** for each row of `archive.outbox()`, `archive.set_status(chat, id, Delivery::Failed, now)`
     and `archive.dequeue(chat, id)`, then `emit_chat` for each chat touched and `emit(Event::Outbox(vec![]))`;
     `outbox_sending = None`. Drafts stay. One log line: "logout: kept chats, n not sent".
   - Then `archive.set_meta("kept", "1")`, `self.kept = self.me_pn.clone()`, `emit(Event::KeptChats(self.kept
     .clone()))`, `set_status(LinkStatus::LoggedOut)`.
   - The existing logout tests (`*_cannot_cross_account_sessions` and the tests in the four submodules that call
     `on_logged_out`) are split: those that test session counters keep calling `on_logged_out`; those that test that
     the account is gone call `on_logged_out` then `forget_account()`.
2. **Kept chats as a state.**
   - Worker field `kept: Option<String>`. It is set from the archive's `meta` (`kept` = "1" and `me_pn` present), not
     from the session file, because pairing creates `session.db` again. In `run`, after the archive opens, with
     `kept` set the worker loads the archive as today (chats, drafts, starred and search are served from it), emits
     `Event::KeptChats(Some(number))` and `LinkStatus::LoggedOut`, and does not call `start_bot()`. With `kept` not
     set it emits `Event::KeptChats(None)` and starts as today.
   - **`Command::StartPairing`** (new): with `kept` set, deletes any half-made `session.db` and calls `start_bot()`;
     otherwise ignored. `Command::Reconnect` while `kept` is set and `client` is `None` is ignored with the log line
     "kept chats: reconnect ignored", so the service's watchdog and network reconnects cannot start pairing.
   - **What runs while kept:** `fn while_kept(command: &Command) -> KeptRule` names every `Command` variant (no
     wildcard, so a new variant must be classified), with `enum KeptRule { Run, Drop, RefuseSend, Refuse(NotLinkedWhat)
     }` and `enum NotLinkedWhat { Change, Download, Profile, Call }`. The classes:
     - `Run`: reads of the archive and its search; `SaveDraft` and `ClearDraft` (local only); the chat export;
       `LoadStorageStats`, `ClearMediaCache`; `SetProxy`, `SetHistoryPrefetch` (stored, used once linked);
       `StartPairing`, `PairWithPhone`, `Relink` and `Reconnect` (each starts or refreshes pairing only after
       `StartPairing`; before it, `Relink` and `Reconnect` are ignored as above); `WipeLocalData`; `Unlink`;
       `Shutdown`; and the worker's internal commands that answer a request it made itself.
     - `Drop` (nothing done, nothing said): what the app sends by itself and the user never sees fail, such as
       `MarkRead`, `MarkPlayed`, presence and typing, `SetOnline`, avatar and group-detail fetches.
     - `RefuseSend`: every command that ends in `queue_outgoing` or a library send (`SendText`, `SendUpload`,
       `SendVoice`, `Forward`, reactions, edits, deletes for everyone, poll votes). It emits `Event::SendRefused {
       reason: Refusal::Unlinked, .. }` with the unsent content, as today's refusals do, and never reaches the outbox.
     - `Refuse(what)`: any other change the user makes that needs WhatsApp: chat changes (archive, pin, mute,
       star, labels, block, group changes) are `Change`; a media download is `Download`; `SetProfile`,
       `SetProfilePicture`, `RemoveProfilePicture` are `Profile`; call commands are `Call`. It emits
       `Event::NotLinked { what }` and nothing else.
     A variant the builder cannot place by these rules is a "Decided while building" line.
   - `Refusal::Unlinked` is new (`backend.rs` 1796); the desktop's match (`app.rs` 5809) gains its arm with the words
     "Link ZapFast again to send messages."
   - **The same number links again:** in `E::PairSuccess`, when `kept` is some and `pair.id`'s number equals it, the
     worker clears `meta` `kept`, sets `kept = None`, emits `Event::KeptChats(None)` and carries on with the archive.
     The first sync's replay is the library's as on any link.
   - **The desktop** sends `StartPairing` itself when it gets `KeptChats(Some(_))`, so it shows the QR after a
     logout as today, with the chats kept.
3. **`WipeLocalData`.**
   - Refused while `kept` is `None` and a session exists (a live link), with `Event::LocalDataWiped { ok: false,
     refused: true }` and nothing changed. A second `WipeLocalData` while one runs is ignored. Otherwise:
     1. `stop_bot()` if pairing is running; `stop_chat_export()`; write the marker file `state/wipe-pending`;
     2. `let identity = archive_key_identity(&dirs.archive_db())`; `let old = std::mem::replace(&mut self.archive,
        Archive::in_memory()?)` and drop `old`, so no connection holds the file;
     3. `forget_archive_key(&identity)` (its doc gains: "or when the archive is being wiped, after its connection is
        closed"); if this fails, delete the marker, reopen the archive with `Archive::open`, emit
        `LocalDataWiped { ok: false, refused: false }` and stop: nothing is lost, the wipe can be tried again;
     4. delete `archive.db` with `-wal`, `-shm`, `-journal`, `session.db` likewise, and the media and avatar cache
        folders; each failure is logged by kind and the step goes on;
     5. `self.archive = Archive::open(&dirs.archive_db())` in `spawn_blocking` (a new file and a new key under the
        same name);
     6. `forget_account()`; `kept = None`; delete the marker if steps 4 and 5 succeeded;
     7. emit `LocalDataWiped { ok, refused: false }` (`ok` false if step 4 or 5 failed), then `KeptChats(None)`; with
        `ok`, `start_bot()`.
   - **A wipe that stopped after step 3** (a failure in steps 4 or 5, or the app killed): the marker stays. At the
     next start, `run` sees the marker before opening the archive, deletes the files of step 4 itself, opens a new
     archive, deletes the marker and starts with `KeptChats(None)` as a fresh install. This needs no exposed
     `StartOverArchive`. While the marker stays in the running process, `StartPairing` is refused, and
     `WipeLocalData` repeats steps 4 to 7.
4. **Another number.** In `E::PairSuccess`, before `remember_identity`, when `kept` is some and `pair.id`'s number
   differs, the worker does not call `remember_identity`, calls `client.logout()`, drops every sync event until the
   resulting `LoggedOut` (log line "kept chats: sync of another number dropped"), keeps the archive, its `meta` and
   `me_pn` as they were, and emits `Event::OtherNumber` (no number in the event) and `KeptChats(Some(kept))`. The
   `LoggedOut` that follows goes through requirement 1 with the kept number. The archive is never written with the
   new number.
5. **`RemoveProfilePicture`:** `client.profile().remove_profile_picture()` (the library at `719f294`), answered like
   requirement 6.
6. **Typed answers.**
   - `Event::ProfileAnswer { change: ProfileChange, outcome: ProfileOutcome }`, `enum ProfileChange { Name, About,
     Picture, RemovePicture }`, `enum ProfileOutcome { Saved, Offline, Refused }`, emitted by `set_profile` (one per
     field sent), `SetProfilePicture` and `RemoveProfilePicture`, beside today's `Event::Error` for the desktop.
     `Refused` carries no text; the library's error is logged by kind only.
   - `Event::UnlinkAnswer { phone_confirmed: bool }`: from `Command::Unlink`, true when the deregistration
     succeeded; false when it failed, was `NotAttempted`, or there was no client.
   - `Event::PhoneKeepsChatsArchived(Option<bool>)`: `phone_unarchive_chats.map(|u| !u)`, emitted after the start
     read, on `UnarchiveChatsSettingUpdate`, and `None` from `forget_account()`.
7. **The proxy's log line** (3399) becomes "connecting through a proxy", with no address or user name (spec: logs
   never hold them).
8. **Tests** (in `worker.rs`'s test module, on a new `kept_tests::worker(dir)` helper that opens a file archive in a
   temporary folder; the key store is a field `keys: Box<dyn ArchiveKeys>` on the worker, real by default and a
   recording fake in these tests, so no global store is installed): a logout keeps chats, drafts, stars, `me_pn`,
   the caches and `meta` `kept`, leaves `client` `None`, empties the outbox into `Failed` rows and starts no
   pairing; a start with `kept` reports `KeptChats(Some)` and `LoggedOut` and starts no pairing, also after a
   restart in the middle of pairing; `Reconnect` and `Relink` before `StartPairing` are ignored; `StartPairing`,
   then `PairWithPhone`, start it; each `KeptRule` class on two of its commands; a send while kept is refused
   `Unlinked` and the outbox stays empty; the same number clears `kept`; another number logs out before
   `remember_identity`, drops its sync and leaves the archive's rows and `meta` unchanged; `WipeLocalData` on a live
   link is refused; a wipe while pairing stops pairing first; a wipe forgets the key before deleting the file (the
   recording fake), leaves a new key and an empty archive, and reports failures; a marker left by a stopped wipe is
   finished at the next start; `ClearMediaCache` leaves the archive; `ProfileAnswer` for each change and outcome;
   `UnlinkAnswer` for each deregistration outcome; `PhoneKeepsChatsArchived` at start, on update and on a wipe. No
   test holds a real number or name. The desktop builds in the fork's CI.

### Bridge contract (`rust/zapfast-ffi/src/`)

- **`api.rs`:**
  - `CoreConfig` gains `proxy: String` (empty for none), `history_prefetch: bool` and `logs_dir: String`
    (`filesDir/logs`). Its `Debug` becomes hand-written and prints `proxy` only as "on" or "off".
  - `FfiCommand` gains `SetProfile { name: Option<String>, about: Option<String> }`, `SetProfilePicture { jpeg:
    Vec<u8> }`, `RemoveProfilePicture`, `SetHistoryPrefetch { on: bool, focused: Option<String> }`, `Unlink`,
    `StartPairing`, `WipeLocalData`, `SetProxy { setting: String }`, `LoadStorageStats { token: u64 }`,
    `ClearMediaCache { token: u64 }`.
  - `FfiEvent` gains `Profile { name: Option<String>, about: Option<String> }` (from `Event::Me`, beside today's
    `Account`), `ProfileAnswer { change: FfiProfileChange, outcome: FfiProfileOutcome }`, `UnlinkAnswer {
    phone_confirmed: bool }`, `KeptChats { number: Option<String> }`, `OtherNumber`, `LocalDataWiped { ok: bool,
    refused: bool }`, `PhoneKeepsChatsArchived { kept: Option<bool> }`, `NotLinked { what: FfiNotLinked }`,
    `StorageStats { stats: Option<FfiStorageStats>, token: u64, cleared: bool }` with `FfiStorageStats { images,
    image_bytes, videos, video_bytes, stickers, sticker_bytes, other, other_bytes }`.
  - `FfiRefusal` gains `Unlinked`.
  - `ZapCore` keeps the `AccountDirs` that `spawn` builds and gains `fn archive_bytes(&self) -> u64` (the sizes of
    `archive.db` and its `-wal`; 0 when missing); a free function `#[uniffi::export] fn check_proxy(address: String) ->
    Option<String>` (`zapfast::proxy::Proxy::parse`'s message, `None` when it parses).
  - `Debug` arms for the new variants print no number, name, About or proxy text.
- **`core.rs`:** `spawn` calls `zapfast::proxy::configure(&config.proxy)` before `Backend::spawn`, so the first
  connection uses it, and sends `SetHistoryPrefetch { on: config.history_prefetch, focused: None }` as its first
  command.
- **`map.rs`:** the new commands map one to one; `Event::Me` gives both `Account` and `Profile`; the new events map
  one to one; `Refusal::Unlinked` maps to `FfiRefusal::Unlinked`. `SetProfile`, `SetProfilePicture`,
  `SetHistoryPrefetch`, `Unlink`, `SetProxy`, `LoadStorageStats`, `ClearMediaCache` and `StorageStats` leave the
  not-exposed lists. `Relink`, `RemoveAccount`, `StartOverArchive` and `SetKeepChatsArchived` stay there; the doc
  comment says why (spec "The fork change").
- **`logging.rs`, the core's log file:**
  - `init(level, logs_dir)` installs one `log::Log`, `Tee`, that writes each record to `android_logger`'s
    `AndroidLogger` with today's filter (only on Android, `#[cfg(target_os = "android")]`) and, when it passes the
    release filter (`LogLevel::Info`, in every build), to `RingFile`.
  - `RingFile` (a plain module, tested on the host) appends the redacted line (`redacted(...)`, today's) with a
    timestamp to `logs_dir/core.log`. On open it counts the file's lines; after each 1,000 lines past 5,000 it
    rewrites the file with the last 5,000 (a temporary file, then a rename). It holds a `Mutex` and never panics: a
    write failure turns it off for the process with one logcat warning.
- **`tests.rs`:** each new mapping both ways; `Me` to both events; the not-exposed list no longer names the exposed
  commands; `check_proxy` with the spec's examples and a bad one; `archive_bytes` on a temporary folder; `CoreConfig`'s
  `Debug` hides the proxy; `RingFile` keeps 5,000 lines across a reopen, writes only release-level lines under a
  debug-level logger, redacts a fixture line holding a JID, a long number and a base64 blob, and survives an
  unwritable folder.

### The model types (`:core:model`)

`main/` of `core/model`, files new unless named:

- `Settings.kt`: `enum class ThemeChoice { Light, Dark, System }`; `data class Appearance(val theme: ThemeChoice =
  System, val amoled: Boolean = false, val doodle: Boolean = true, val enterSends: Boolean = false)`; `enum class
  DownloadWhen { Always, WifiOnly, Never }`; `enum class DownloadKind { Photos, VoiceNotes, AudioFiles, Videos,
  Documents }` with `fun MediaKind.downloadKind()` (`Photo` and `Gif` to `Photos`, `Voice` to `VoiceNotes`, `Audio`
  to `AudioFiles`, `Video` to `Videos`, `Document` to `Documents`; `Voice` and `Audio` are item 14's); `data class
  DownloadRules(val rules: Map<DownloadKind, DownloadWhen>)` with `DEFAULT` (Photos and VoiceNotes `Always`, the
  rest `WifiOnly`, spec "Storage & data"); `data class ProxySetting(val enabled: Boolean, val address: String, val
  user: String, val hasPassword: Boolean)`; `sealed interface ProxyError { object Empty; object NeedsUser; data
  class Bad(val message: String) }`; `data class Licence(val name: String, val version: String, val licence:
  String, val text: String)`.
- `Profile.kt`: `data class OwnProfile(val number: String?, val name: String?, val about: String?)`; `enum class
  ProfileChange { Name, About, Picture, RemovePicture }`; `enum class ProfileOutcome { Saved, Offline, Refused,
  Invalid }` (`Invalid` is the app's own: a blank name, a text over its limit, a photo that is not square; the core
  never sends it); `data class ProfileAnswer(val change: ProfileChange, val outcome: ProfileOutcome)`.
- `LocalData.kt`: `sealed interface LocalData { object Unknown; object Linked; data class Kept(val number: String);
  object Empty }`; `enum class WipeResult { Done, Failed, Refused }`; `enum class NotLinkedWhat { Change, Download,
  Profile, Call }`; `data class UnlinkResult(val phoneConfirmed: Boolean, val wipe: WipeResult?)`; `data class
  StorageUsage(val photos: Long, val videos: Long, val stickers: Long, val other: Long, val chats: Long)` in bytes,
  with `total`; `data class StorageAnswer(val token: Long, val usage: StorageUsage?, val cleared: Boolean)`.
- `Composer.kt` (edited): `Writable` gains `Unlinked`; `enum class Refusal` (same file) gains `Unlinked`.

### Bridge flows (`CoreBridge`, `RealCoreBridge`, `FakeCoreBridge`)

- New on `CoreBridge`: `val profile: StateFlow<OwnProfile?>`; `val profileAnswers: SharedFlow<ProfileAnswer>`; `val
  localData: StateFlow<LocalData>`; `val otherNumber: SharedFlow<Unit>`; `val wipes: SharedFlow<WipeResult>`; `val
  unlinkAnswers: SharedFlow<Boolean>`; `val phoneKeepsArchived: StateFlow<Boolean?>`; `val notLinked:
  SharedFlow<NotLinkedWhat>`; `val storage: SharedFlow<StorageAnswer>` (`usage.chats` left 0 here); `val stateSince:
  StateFlow<Long>` (the clock time of the last `Link` status change, for Diagnostics); `fun archiveBytes(): Long`;
  `fun checkProxy(address: String): String?`. `CoreHandle` gains `archiveBytes()`.
- **`localData`**, set in the event sink: `KeptChats(Some(n))` gives `Kept(n)`. `KeptChats(None)` gives `Linked`
  when the last link status is `Connected`, `Connecting` or `Disconnected`, and `Empty` otherwise; a later
  `Connected` turns `Empty` into `Linked`. `LocalDataWiped { ok = true }` gives `Empty` (the core sends
  `KeptChats(None)` right after it). `Unknown` is only the value before the core's first `KeptChats`.
- **The rule in `onLink` changes** (spec "Bridge"): on `Unlinked` and `LoggedOut` it no longer sets `mutableChats` to
  null. `forgetPeople()` is split: `forgetSession()` (presence, typing, `mutableWaiting`, `timerSaving`) runs there
  as today; `forgetAccount()` (chats, contacts, own ids, drafts, blocked, previews setting, and item 23's
  `lockedChats` reset, which lives here) runs on `LocalDataWiped { ok = true }`. The comment becomes "Chats are
  dropped only after a wipe (spec 044); kept chats stay readable."
- `stop()` resets the new state flows beside today's resets; `localData` goes back to `Unknown`.
- **`StartSettings`** (new interface in `:core:bridge`): `fun proxy(): String; fun historyPrefetch(): Boolean; fun
  logsDir(): String`. `CoreLauncher` takes it and puts the three in `CoreConfig`. `:core:data` implements it
  (`StoredStartSettings`) with a `runBlocking` read of the two stores, bounded to 2 seconds with the defaults after
  that; the launcher already runs off the main thread in the service. This keeps `:core:bridge` free of `:core:data`.
- `FakeCoreBridge` gains every flow with setters, and records the new commands for tests.

### ZapFast setting stores (`:core:data`, `data/settings/`)

Each is a typed DataStore in `filesDir/datastore/` (TRD T-19), with a `ReplaceFileCorruptionHandler` giving the
default, and a read failure logged and answered with the default, as `LinkedStore` does. Each serializer writes a
leading format byte (1) and then the fields below, so a later field can be added.

| Store | File | Holds (after the format byte) |
|---|---|---|
| `AppearanceStore` | `appearance.pb` | theme ordinal, then three bytes 0 or 1 for AMOLED, doodle, Enter sends |
| `NotificationPrefsStore` | `notifications.pb` | one byte, show previews (default 1) |
| `DownloadRulesStore` | `downloads.pb` | five bytes, one `DownloadWhen` ordinal per `DownloadKind` in order |
| `HistoryStore` | `history.pb` | one byte, fetch older history (default 0) |
| `ProxyStore` | `proxy.pb` | enabled byte, then address and user as length-prefixed UTF-8 (no password) |
| `QuickReplyStore` | `quick_replies.pb` | four length-prefixed UTF-8 texts, an empty one meaning item 25's preset |

- `ProxySecret`: `interface ProxySecret { fun get(): String?; fun set(value: String); fun delete() }`,
  `KeystoreProxySecret` over `KeystoreSecretStore(File(noBackupFilesDir, "proxy"), "zapfast_proxy")`, as item 19's
  GIPHY key. It holds the whole setting the core gets (`scheme://user:password@host:port`, user and password
  percent-encoded), because that string holds the password; `ProxyStore` holds what the screen shows.
- None of these is cleared by a logout or a wipe (spec: ZapFast settings stay).

### Repositories (`:core:data`)

Every wait below subscribes to the answer flow before it sends the command, as items 21 and 23 do, so an answer that
comes at once is not missed.

- **Slice A, `data/settings/ProfileRepository.kt`:**
  - `val profile: StateFlow<OwnProfile?>` from the bridge.
  - `suspend fun setName(name: String): ProfileOutcome` and `setAbout(about: String)`: a blank name, or more than 25
    and 139 Unicode code points, answers `Invalid` with nothing sent; one change in flight per field, a second waits
    for the first answer (spec "Two changes at once"); sends `SetProfile` and waits for the matching
    `ProfileAnswer` up to 30 seconds, else `Refused`. While `localData` is `Kept`, answers `Offline` with nothing
    sent.
  - `suspend fun setPhoto(bitmap: Bitmap): ProfileOutcome`: `ProfilePhoto.encode(bitmap)` (below), `Invalid` when
    it returns null, then `SetProfilePicture`; `removePhoto()` sends `RemoveProfilePicture`; the same wait.
  - `ProfilePhoto.encode(bitmap): ByteArray?`: null for a non-square bitmap; otherwise scales it to at most 640 px a
    side, draws it into a new `ARGB_8888` bitmap and compresses to JPEG at quality 85, so no source metadata can be
    copied.
- **Slice B, `data/settings/AppearanceRepository.kt`:** `val appearance: StateFlow<Appearance>` (started eagerly in
  `@ApplicationScope` from `Appearance()`, then the stored value) and one setter per field. Change 024's theme reads
  it in part 2. `val phoneKeepsArchived` passes the bridge's flow.
- **Slice C:** item 16's `MessageNotifications` takes `showPreviews` from `NotificationPrefsStore`: false builds
  every message notification as the public version it already builds (Reply and Mark as read kept), on top of item
  23's lock-screen rule. Item 25's `QuickReplies` (string resource ids today) becomes `val replies:
  StateFlow<List<String>>` (the store's texts, an empty one replaced by `context.getString` of the preset) with
  `edit(index, text)` (1 to 120 characters, not blank) and `reset()`.
- **Slice D:**
  - `data/settings/StorageRepository.kt`: `suspend fun usage(): StorageUsage?` sends `LoadStorageStats` with a new
    token and waits for its answer (10 seconds), adding `bridge.archiveBytes()` as `chats`; `suspend fun clear():
    Long?` takes `usage()` as the before figure, cancels running downloads with item 12's `MediaRepository`'s new
    `cancelAll()` (it calls the existing `cancel(key)` for each running key), sends `ClearMediaCache`, and answers
    before minus the `cleared` answer's stats (spec "Clear cache while a download runs").
  - Item 12's `AutoDownload.allows(kind, sizeBytes, network)` gains `rules: DownloadRules`: the rule of
    `kind.downloadKind()` decides between metered and unmetered networks (`Always`: both, `WifiOnly`: unmetered,
    `Never`: neither); the 64 MiB limit, roaming, Data Saver, the on-screen rule and the cancel on a network change
    stay as they are. Stickers keep their built rule. `MediaRepository` reads the rules from `DownloadRulesStore`.
    With the defaults, Wi-Fi still allows every kind and mobile data allows photos, GIFs and voice notes.
  - `HistoryRepository`: `setFetchOlder(on)` stores and sends `SetHistoryPrefetch`; the start value goes through
    `StartSettings`.
- **Slice E, `data/link/`:**
  - `LinkedDeviceRepository`: `relink()` sends `Reconnect` (spec: Relink is the core's `Reconnect`); `suspend fun
    unlink(wipe: Boolean): UnlinkResult` sends `Unlink`, waits for `UnlinkAnswer` (30 seconds, else
    `phoneConfirmed = false`) and for `localData` becoming `Kept` (30 more seconds), then with `wipe` calls `wipe()`.
    The core itself ends a running call and chat export at the logout (requirement 1).
  - `suspend fun wipe(): WipeResult` sends `WipeLocalData` and waits for `LocalDataWiped` (60 seconds, else
    `Failed`); `Done` then runs `WipeCleaners`. While a wipe has failed and none has succeeded since,
    `wipeFailed: StateFlow<Boolean>` is true (part 2 keeps Link again disabled, spec AC-27); it lives in memory, since
    the core finishes a stopped wipe at the next start (requirement 3). `fun linkAgain()` sends `StartPairing`.
  - `KeptChatsGuard`: `val readOnly: StateFlow<Boolean>` (true while `localData` is `Kept`); `writable()` gains a
    `readOnly` argument, first in its `when`: `Writable.Unlinked`. Item 15's `ShareIntake` and `LinkRouter` open the
    chat with nothing queued while `readOnly`, and its "Sent" confirmation is not shown (spec "Shares and links").
  - `OtherNumberNotice`: holds the last `otherNumber` event until `linkAgain()` or `wipe()`, for part 2's dialog and
    for "Before part 2".
  - `ViewChatsGate`: `suspend fun open(): ViewChats` with `enum class ViewChats { Open, OpenNoScreenLock, Cancelled
    }`: with `DeviceSecurity.hasScreenLock()`, asks item 23's `Authenticator` each time (`Open` or `Cancelled`);
    without a screen lock, `OpenNoScreenLock` for the line (spec question 5). Part 2's "Device unlinked" calls it.
- **Slice F, `data/settings/ProxyRepository.kt`:** `fun check(address, user, password): ProxyError?` (`Empty` for an
  empty address; `NeedsUser` for a password with no user name, "Enter the user name too."; then `Bad` with
  `bridge.checkProxy` of the built setting); `suspend fun save(address: String, user: String, password: String?)`
  (null keeps the stored password) stores, builds the setting into `ProxySecret` and sends `SetProxy`; `turnOff()`
  stores `enabled = false`, deletes the secret and sends `SetProxy("")`. An address that already holds a user name is
  used as typed, with the user fields ignored.
- **Slice G, `data/diagnostics/`:**
  - `ZapLog`, `LogRing`, `Redactor`: see "Logging and the log file".
  - `DiagnosticsExporter`: `suspend fun build(): File?` empties `cacheDir/diagnostics/`, then writes
    `zapfast-diagnostics.zip` there with `zapfast.log` (`LogRing`'s last 5,000 lines), `core.log` (the bridge's file,
    run through `Redactor` again), the newest five `crash-*.txt` from `filesDir/logs/` (item 29's, run through
    `Redactor`), and `device.txt` (Android version, model, ABI, ZapFast version name and code, core commit, library
    revision, the connection state and since when, "Proxy: on" or "off", the battery state): three to eight entries.
    Nothing else is opened: the zip writer takes only those sources by path. It then schedules the zip's deletion
    after an hour in `@ApplicationScope`. `fun sweep()` empties `cacheDir/diagnostics/` and is called at app start,
    so the zip goes after an hour or at the next start, whichever comes first (spec AC-32).
  - `ConnectionDetails`: the state and `stateSince`, proxy on or off, battery restricted or not, and the two
    revisions from `AppInfo` (below).
  - `AppInfo` (interface in `:core:data`): `versionName`, `versionCode`, `coreCommit`, `libraryRev`, implemented in
    `:app` from its `BuildConfig` (`CORE_COMMIT` exists there; the build adds `LIBRARY_REV`, read from
    `core/zapfast/Cargo.lock`'s `whatsapp-rust` source line). `:core:data` has no `BuildConfig` of its own.
  - `FileHandover` (item 12) gains `share(file: File, mime: String)`: `ACTION_SEND` with the provider's link, for any
    file under the provider's paths; `media_paths.xml` gains `<cache-path name="diagnostics" path="diagnostics/" />`.
- **`WipeCleaners`:** `interface WipeCleaner { suspend fun clear() }`; each earlier item's account clean-up is bound
  into a Hilt multibinding `Set<WipeCleaner>`. `WipeCleaners.run()` calls each in turn on `Dispatchers.IO`, logs a
  failure by the cleaner's class name and goes on; order does not matter, since each clears only its own store.

### Earlier items' code

Pieces that today clear something on `Unlinked` or `LoggedOut` are sorted by one rule. What is the account's data
(chats and what is derived from them: contacts, labels, pins, the blocklist, the default timer, locked chats,
shortcuts, expressions, call history) is cleared only by a wipe, through `WipeCleaners`. What belongs to the session
(a live or waiting call, ringing, playback, typing, presence, the composer's overlay, notifications) still goes at a
logout as today. The send queue is the core's and ends at the logout (requirement 1).

The pieces known now:

| Item | Piece | Today | After part 1 |
|---|---|---|---|
| bridge (015) | `onLink`: `mutableChats = null`, `forgetPeople()` | on `Unlinked`/`LoggedOut` | split as in "Bridge flows" |
| 15 (030) | `ShortcutPublisher` clean-up | on unlink | on a wipe; kept chats keep their shortcuts |
| 16 (031) | notifications withdrawn | on `LoggedOut` | unchanged |
| 19 (034) | `ExpressionsCleaner` (its contents as plan 034 lists them) | on `Unlinked`/`LoggedOut` | on a wipe |
| 23 (038) | `lockedChats` reset in the bridge's `onLink` | on `Unlinked`/`LoggedOut` | on a wipe, in `forgetAccount()` |
| 25 (040) | the live call, ringing and phone-only notices | on `Unlinked`/`LoggedOut` | unchanged |
| 25 (040) | `CallDeletions.clear()` | on unlink | on a wipe |

When building, the builder searches every module for reactions to `Unlinked`, `LoggedOut` and `linked == false`, sorts
each by the rule, and lists every one in `build.md`. Each moved clean-up becomes a `WipeCleaner`, and its test
changes from "on unlink" to "on a wipe, not on a logout".

### Logging and the log file

- **`ZapLog`** (`:core:model`, `model/log/ZapLog.kt`, pure Kotlin): `object ZapLog { fun i(msg: String); fun w(msg:
  String); fun e(msg: String); fun d(msg: () -> String); var sink: LogSink }` with `fun interface LogSink { fun
  write(level: Int, msg: String) }`, the tag always `zapfast`. The default sink writes nothing (JVM tests).
- **`AndroidLogSink`** (`:core:data`): writes to `android.util.Log`, and info and above to `LogRing`; debug goes to
  Logcat only when `AppInfo.debug`. `ZapFastApplication.onCreate` installs it first.
- **`LogRing`**: appends `Redactor.redact(line)` with a timestamp to `filesDir/logs/zapfast.log` on one background
  thread (a `Channel` with 1,000 slots, dropping the oldest when full, never blocking a caller). On open it counts
  the file's lines; after every 1,000 past 5,000 it rewrites the file with the last 5,000, as the core's `RingFile`.
- **`Redactor`**: removes JIDs (`\S+@(s\.whatsapp\.net|g\.us|lid|broadcast|newsletter|c\.us)`), any run of 7 or
  more digits, counting digits only and allowing a leading `+` and single spaces or dashes between them, base64 runs
  of 24 or more characters, URLs with a scheme (which covers proxy addresses with their credentials), 32-character
  key-like runs (the GIPHY key's form) and 8-character pairing codes (`[A-Z0-9]{4}-[A-Z0-9]{4}`), each replaced by
  `[…]`.
- **The mechanical step:** every `android.util.Log` call in the app's modules becomes `ZapLog`, and detekt's
  `ForbiddenMethodCall` forbids `android.util.Log.*` outside `AndroidLogSink` (question 1). Earlier plans that
  name `android.util.Log` keep their words; their lines go through `ZapLog`.
- Part 1's own lines, prefix per piece: `profile: saved Name`, `storage: cleared`, `link: unlink, phone confirmed`,
  `link: wipe Done`, `link: other number`, `proxy: on` / `off`, `diagnostics: built n files`. No number, name,
  About, address or text.

### The licences list

- **Android:** the AboutLibraries Gradle plugin (`com.mikepenz.aboutlibraries.plugin`, a new catalog entry, the
  version current when built) on `:app`, writing its JSON into the app's resources at build, with licence texts;
  only its `core` library at runtime, not its UI (question 2).
- **Rust:** `cargo about generate` over `rust/zapfast-ffi` with `about.toml` (accepted licences) and a JSON template
  `about.hbs`. There is no Gradle task for the Rust build (`scripts/build-core.sh` builds it in WSL, CI's `rust` job
  checks it), so the output, `android/app/src/main/assets/licences-rust.json`, is checked in: `build-core.sh` writes
  it after each build, and CI's `rust` job runs the same command and fails when the result differs from the
  checked-in file. `cargo-about` is installed in CI by `cargo install --locked cargo-about` at a pinned version.
- `LicenceRepository` (`:core:data`) reads both into one sorted list of `Licence`.
- `LicenceRepositoryTest` reads both files from the source sets (Robolectric for the resource) and checks that a
  known crate (`uniffi`) and a known library (`androidx.core`) are listed (spec AC-34's build part).

### Files that change

| File | Change |
|---|---|
| fork: `src/backend/worker.rs`, `src/backend.rs`, `src/archive/encryption.rs`, `src/app.rs` | the fork pull request ("Fork requirements") |
| `core/zapfast` (submodule) | moved once to the fork's merged change |
| `rust/zapfast-ffi/src/api.rs`, `core.rs`, `map.rs`, `logging.rs`, `tests.rs` | edited: the contract, the start settings, the log file, the tests |
| `rust/zapfast-ffi/about.toml`, `about.hbs`; `scripts/build-core.sh`; `.github/workflows/ci.yml` | new and edited: the Rust licences |
| `android/app/src/main/assets/licences-rust.json` | new, generated |
| `core/model`: `Settings.kt`, `Profile.kt`, `LocalData.kt`, `log/ZapLog.kt` | new |
| `core/model`: `Composer.kt` | edited: `Writable.Unlinked`, `Refusal.Unlinked` |
| `core/bridge`: `CoreBridge.kt`, `RealCoreBridge.kt`, `CoreHandle.kt`, `CoreLauncher.kt` | edited: the flows, `onLink`, `archiveBytes`, the start settings |
| `core/bridge`: `StartSettings.kt`, `SettingsMappers.kt` | new |
| `core/testing`: `FakeCoreBridge.kt`, `FakeMediaRepository.kt` | edited |
| `core/testing`: `FakeProxySecret.kt`, `FakeStartSettings.kt` | new |
| `core/data/settings/`: the six stores and their serializers, `ProxySecret.kt`, `StoredStartSettings.kt` | new |
| `core/data/settings/`: `ProfileRepository.kt`, `ProfilePhoto.kt`, `AppearanceRepository.kt`, `StorageRepository.kt`, `HistoryRepository.kt`, `ProxyRepository.kt`, `LicenceRepository.kt` | new |
| `core/data/link/`: `LinkedDeviceRepository.kt`, `KeptChatsGuard.kt`, `OtherNumberNotice.kt`, `ViewChatsGate.kt`, `WipeCleaners.kt` | new |
| `core/data/diagnostics/`: `AndroidLogSink.kt`, `LogRing.kt`, `Redactor.kt`, `DiagnosticsExporter.kt`, `ConnectionDetails.kt`, `AppInfo.kt` | new |
| `core/data`: `Writable.kt`, `media/AutoDownload.kt`, `media/MediaRepository.kt`, `media/FileHandover.kt`, `DataModule.kt` | edited: `readOnly`; the rules and `cancelAll`; `share`; the bindings |
| items 15, 16, 19, 23, 25's pieces in "Earlier items' code", and any the search finds; item 15's `ShareIntake.kt`, `LinkRouter.kt`; item 16's `MessageNotifications.kt`; item 25's `QuickReplies.kt` | edited |
| `writable()`'s and `Refusal`'s callers: `feature/conversation`'s `ComposerController.kt`, `ConversationViewModel.kt`, `ConversationMappers.kt`, `feature/chats`' `ChatRows.kt` | edited: the new values, with one string each (`composer_unlinked`, `refusal_unlinked`) |
| `feature/onboarding`: `LinkViewModel.kt` | edited: "Before part 2" |
| `app`: `ZapFastApplication.kt`, `AppInfoImpl.kt` (new), `build.gradle.kts`, `src/main/res/xml/media_paths.xml`; `gradle/libs.versions.toml` | edited: `ZapLog`'s sink, the sweep, `AppInfo`, `LIBRARY_REV`, the licences plugin, the diagnostics path |
| `config/detekt/detekt.yml` | edited: `ForbiddenMethodCall` for `android.util.Log` |
| every module's `android.util.Log` call | edited: `ZapLog` (mechanical) |
| new tests: model `SettingsTest`; data `AppearanceStoreTest`, `DownloadRulesStoreTest`, `ProxyStoreTest`, `QuickReplyStoreTest`, `ProfileRepositoryTest`, `ProfilePhotoTest`, `StorageRepositoryTest`, `HistoryRepositoryTest`, `LinkedDeviceRepositoryTest`, `KeptChatsGuardTest`, `ViewChatsGateTest`, `WipeCleanersTest`, `ProxyRepositoryTest`, `RedactorTest`, `LogRingTest`, `DiagnosticsExporterTest`, `LicenceRepositoryTest`, `StoredStartSettingsTest` | new |
| edited tests: `RealCoreBridgeTest`, `WritableTest`, `AutoDownloadTest`, `MediaRepositoryTest`, `FileHandoverTest`, `MessageNotificationsTest`, `QuickRepliesTest`, `ShareIntakeTest`, `LinkRouterTest`, `LinkViewModelTest`, the composer and chat-row tests, the clean-up tests in the table | edited |
| `CLAUDE.md`, `docs/system-review/01-…`, `02-…`, `08-…`, `09-…`, `10-platform.md`, `docs/changes/044-settings/build.md`, `docs/handover.md`, `docs/triage.md` | edited when built |

Paths under `core/`, `feature/` and `app` are in `android/`, with `main/` as in "Words used here". Migrations: none in
the app (the stores are new files). The core's archive gains one `meta` key; an archive cleared by a logout before
this change stays empty.

### Order of work

1. **The fork pull request** ("Fork requirements"), merged in the fork; the pointer moves in step 4's pull request.
2. **`ZapLog`, `AndroidLogSink`, `LogRing`, `Redactor`, `AppInfo`** and the mechanical step, with detekt's rule.
3. **The model types and the setting stores**, with `StoredStartSettings` and their tests.
4. **Bridge and bridge flows, one checkpoint:** contract, start settings, log file, Rust tests; then the bindings,
   `RealCoreBridge`'s arms (its `when (event)` has no `else`), the `onLink` split, `StartSettings` in
   `CoreLauncher`, `FakeCoreBridge`, `RealCoreBridgeTest`; then the callers of the new `Writable` and `Refusal`
   values, so the app compiles.
5. **Slice E data:** `LinkedDeviceRepository`, `KeptChatsGuard` with `writable()`, `OtherNumberNotice`,
   `ViewChatsGate`, `WipeCleaners` and the clean-up moves, and "Before part 2"'s Link screen change.
6. **Slices A and B data:** `ProfileRepository`, `ProfilePhoto`, `AppearanceRepository`.
7. **Slices C and D data:** previews, quick replies, `StorageRepository`, the download rules, history.
8. **Slices F and G data:** the proxy, `FileHandover.share`, `DiagnosticsExporter`, the licences.
9. **System reviews** describe the new contract; "Decided while building" holds any departure.

Each step leaves `cargo test`, detekt and the unit tests passing. Steps 1 and 4 go in their own pull requests (fork,
then bridge); steps 2 and 3 in one; steps 5 to 9 in one each, as checkpoints.

#### Before part 2

What the owner can see once part 1 is built, before any screen:
- A logout (the primary phone removes ZapFast) keeps the chats. The app goes to the Link screen as today; the Link
  screen sends `StartPairing` when it opens while `localData` is `Kept`, so a QR or code shows (question 3).
- Linking the same number again shows the kept chats at once, and the sync adds the rest.
- Linking another number ends at once; the Link screen shows "These chats belong to another number." in its existing
  error line, and the kept chats stay. Part 2's dialog then offers the wipe.
- Messages waiting at the logout show "Not sent" in their chats.
- Settings themselves do not change: no screen sets them yet, so the stores give their defaults, which are the built
  behaviour.

### Risks

- **Classifying every command:** a command put in the wrong `KeptRule` class would act, or fail silently, while
  unlinked. The match names every variant, so none is left out; the classes are defined above, the fork test checks
  two commands of each class, and the builder lists any variant whose class needed judgment in "Decided while
  building". Riskiest step: 1.
- **A wipe on a full or busy disk** leaves files the key no longer opens; the marker makes the next start finish the
  wipe. Noticed by `LocalDataWiped { ok: false }` and the spec's message.
- **Another number's first sync** may begin before `PairSuccess` in some library versions; the worker drops every
  sync event while the numbers differ, logged, and the fork test checks the archive afterwards.
- **The log file's cost:** writes go through one background thread with a bounded queue; a flood drops the oldest
  lines rather than slowing the app. `LogRingTest` checks 20,000 lines in a burst.
- **The mechanical step** touches every module's logging; it changes no logic, and detekt keeps it complete.
- **Fork pull request order:** every earlier item's fork change touches `backend.rs`'s lists and the worker's match;
  this one rebases on those merged first ("Concerns").

### Proof

| Criterion | Shown by |
|---|---|
| AC-4, AC-5 (data) | `ProfileRepositoryTest` (saved, offline, refused, no answer in 30 s, a second Save waiting, kept chats, limits) |
| AC-6 (data) | `ProfilePhotoTest` (640 px, square only, no metadata in the output's bytes), `ProfileRepositoryTest` |
| AC-7 (data) | fork test (requirement 5), `ProfileRepositoryTest` |
| AC-9 (store) | `AppearanceStoreTest` (each field, a corrupt file, survives a new instance) |
| AC-11 (data) | fork test (requirement 6), `RealCoreBridgeTest` |
| AC-12 | item 16's `MessageNotificationsTest` with previews off |
| AC-14 (data) | `QuickRepliesTest`, `QuickReplyStoreTest` |
| AC-15, AC-16 (data) | `StorageRepositoryTest` (usage with the archive's bytes, clear and bytes freed, downloads cancelled), fork test that the archive survives |
| AC-17 (data) | `AutoDownloadTest` (kind × rule × network × size, Data Saver, roaming) |
| AC-18 | `HistoryRepositoryTest`, `RealCoreBridgeTest` (`CoreConfig` and the first command) |
| AC-20 | `LinkedDeviceRepositoryTest` (`Reconnect` sent, nothing else) |
| AC-21, AC-22, AC-24 (data) | fork tests (requirements 1 and 2), `RealCoreBridgeTest` (chats kept after `LoggedOut`, `localData` after a restart), `WipeCleanersTest` (nothing cleared on a logout) |
| AC-23 (data) | fork test (the `KeptRule` classes), `KeptChatsGuardTest`, `WritableTest` |
| AC-23a (data) | `ViewChatsGateTest` (screen lock: asks each time, cancel; none: opens with the line) |
| AC-25 | `ShareIntakeTest`, `LinkRouterTest` while kept |
| AC-26, AC-27, AC-28 (data) | fork tests (requirement 3, the key's order with the recording fake, the marker), `LinkedDeviceRepositoryTest` (failed, refused, no answer, `wipeFailed`), `WipeCleanersTest` |
| AC-29 (data) | fork test (requirement 4), `LinkedDeviceRepositoryTest` |
| AC-30 (data) | `LinkedDeviceRepositoryTest` (`phoneConfirmed` false) |
| AC-31, AC-32 | `RedactorTest` (each pattern), `DiagnosticsExporterTest` (fixture logs holding fixture numbers, JIDs, a fixture key, a proxy address with a password: the zip's entries are only the named ones and none of the values appears; the zip gone after an hour and at the next start), `tests.rs` (`RingFile`), fork test of the proxy log line |
| AC-33 (data) | `ProxyRepositoryTest` (wrong address, user name missing, saved, off), `ProxyStoreTest` (password only in the secret), `RealCoreBridgeTest` (`CoreConfig.proxy`) |
| AC-34 (build) | `LicenceRepositoryTest`, CI's check of `licences-rust.json` |

AC-1 to AC-3, AC-8, AC-10, AC-13, AC-19, AC-35, the screenshots of AC-9 and AC-34, and the screen half of every row
marked "(data)" are part 2's.

**Commands** (by the builder, in the owner's session): the fork's checks; the Rust checks in WSL (`rust/` and the
core's tests); then module first (`:core:model`, `:core:data`, `:core:bridge`, `:service` compile, detekt, unit
tests); then the full `spotlessCheck detekt lint test verifyRoborazziDebug` once.

**Hands-on (part 1)**, only with the owner's go-ahead in that run (CLAUDE.md Safety: removing a linked device is an
unlink), on the test phone with a test WhatsApp account the owner names, never the owner's own: send a message to a
chat the owner names while the phone is offline, so it waits; remove ZapFast from the primary phone's Linked
devices; restart ZapFast and check that the Link screen shows a code; link the same account again and check that
the chats are there before the sync ends, that the waiting message shows "Not sent", and that it was not sent. No
wipe is run.

### Part 2 (outline; detailed after the overhaul)

- `:feature:settings`: the Settings list with its search list and matcher, the profile card and the battery line,
  Profile with item 13's crop editor, Chats & appearance, Notifications and Quick replies, Storage & data, Linked
  device with the Unlink dialog, Network, Diagnostics, About with the licences screen.
- "Device unlinked" over the app from `localData`, after item 23's app lock; View chats through `ViewChatsGate`;
  the other-number dialog; the `errors` notice posted on a logout and withdrawn on a link or a wipe.
- Change 024's theme reading `AppearanceRepository`; the conversation's doodle and Enter key; the chat list's avatar
  chip; the "You" chat's header.
- The share sheet for the diagnostics zip through the existing `FileProvider` (`FileHandover`).
- The hands-on runs of the spec's "Hands-on checks", recorded in `build.md`.

### Rejected alternatives

- **A new `LinkStatus::Kept` variant:** the desktop matches `LinkStatus` in 20 places; a separate event leaves the
  desktop untouched and keeps `LoggedOut`'s meaning.
- **Reusing `RemoveAccount` or `StartOverArchive` for the wipe:** the first unlinks and removes the account folder
  (a desktop feature), the second only sets an unreadable archive aside (spec "The fork change").
- **Reading the app's own Logcat at export** in place of `ZapLog`: it holds only what Android's buffer kept, loses
  everything across a crash or restart, and is filtered by the debug level (question 1).
- **Showing the core's profile error text:** it can carry the library's error, which can name ids; fixed words per
  outcome say the same thing safely (question 4).
- **Queuing sends while unlinked and dropping them at a wipe:** a later link of the same number would send them
  unasked (spec "Messages waiting at the logout").

## Concerns

- **Fork pull request order:** items 13 and 14, 16, 18 to 23 and 25 have agreed fork changes, and items 26 and 27
  have them in review, all in `backend.rs` and `worker.rs`; this one goes after the ones merged when it is built and
  rebases on them.
- **Earlier items' clean-ups move** ("Earlier items' code"): items 15, 19, 23 and 25 are agreed; the moves are
  recorded here and in their system reviews when built.
- **The spec's "not linked error":** the bridge's `send` returns nothing, so its `FfiError::NotLinked` can never reach
  a send. The core answers with the typed `Refusal::Unlinked` and `Event::NotLinked` instead; the behaviour is the
  spec's.
- **The spec's "core's own message" for profile changes** becomes fixed words per outcome (question 4).
- **The spec's diagnostics folder:** spec 044 names `cacheDir/export/`; this plan uses `cacheDir/diagnostics/`, because
  item 27 empties the export folder. A revision line in the spec records it.
- **TRD §12.3** names the shared media folder as the only shared path; the diagnostics folder joins it. The TRD
  line is the owner's to change.
- **TRD §12.4** gains the core's log file beside `ZapLog`'s; the TRD line is the owner's to change.

## Questions for the owner

1. **The app's log file:** add a small `ZapLog` wrapper that every log line goes through, writing the redacted lines
   to the file the export reads, with a check that forbids logging around it. Without it, the export could only copy
   what Android still holds, which is lost at every restart. I suggest the wrapper.
   **Answer (owner, 2026-12-24):** yes.
2. **The licences list:** the AboutLibraries plugin for the Android libraries and `cargo about` for the Rust crates,
   both run at build time and adding nothing to what the app does at runtime. I suggest both.
   **Answer (owner, 2026-12-24):** yes.
3. **Before the screens exist:** after a logout, the existing Link screen starts linking again as soon as it opens,
   with the chats kept, so linking still works between part 1 and part 2. I suggest this.
   **Answer (owner, 2026-12-24):** yes.
4. **Profile error words:** show "Connect to WhatsApp to change your profile." when offline and "Couldn't change your
   profile. Try again." when WhatsApp refuses, instead of the core's own message, which can carry library details. I
   suggest these words.
   **Answer (owner, 2026-12-24):** yes.
5. **EGM review of this plan:** I suggest running it, since the plan changes what happens to the chats at a logout
   and adds a wipe.
   **Answer (owner, 2026-12-24):** yes.

## Decided while building

None.
