# Plan: settings screens

**Status:** Draft
**Triage:** [TR-072](../../triage.md) · **Spec:** [spec.md](spec.md) · **Branch:** `feature/settings-data` from
`main`; part 2 on `feature/settings-screens` (see "Two parts")
**EGM review:** not run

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
- **When building starts:** after the UI overhaul is done (steps 3a to 3c) and items 12 to 27 have merged, in the
  owner's own Claude Code session; nothing is built in this environment (owner, 2026-12-22). Slice E with the fork
  change may be built first (spec "Slices"); then "Earlier items' code" applies only to the items already merged.

**Words used here.** As in the spec: **the core** is the fork's `core/zapfast` (submodule, at `f3e6f0b`); fork paths
are in `core/zapfast/src/`, with `worker.rs` for `backend/worker.rs` and `archive.rs` for `archive.rs`. **Kept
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
- **Item 12** (change 019): `AutoDownload.allows(kind, sizeBytes, network)` (`data/media/AutoDownload.kt`) and
  `MediaRepository`'s use of it; item 14's (029) voice-note kind in the same rules.
- **Item 13** (change 028): the crop editor's square mode, as item 22 (037) uses it; part 1 needs only its output,
  a `Bitmap`.
- **Item 15** (change 030): `ShortcutPublisher` and its clean-up on unlink; `ShareIntake` and `LinkRouter`, for the
  read-only rule.
- **Item 16** (change 031): `MessageNotifications` (its `redacted` public version), `NotificationPoster`, the
  channels' ids, and its clean-up on `LoggedOut`.
- **Item 19** (change 034): `GiphyKeyStore` and its `GiphySecret` (`KeystoreSecretStore(File(noBackupFilesDir,
  "giphy"), …)`), the pattern the proxy password copies; `ExpressionsCleaner`.
- **Item 21** (change 036): `AvatarRepository` for the owner's own photo.
- **Item 23** (change 038): `DeviceSecurity.hasScreenLock()`, `Authenticator`, `LockedChatRepository` (its
  `lockedChats` reset).
- **Item 25** (change 040): `QuickReplies` (`presets`) and the call pieces that clear on unlink.
- **Item 27** (change 043): nothing is used. Its plan empties `cacheDir/export/` at every start and per export, so
  the diagnostics zip lives in its own folder, `cacheDir/diagnostics/` (owner, 2026-12-24, item 27's question 2).
  The file provider is the existing one (`${applicationId}.media`, `media_paths.xml`, change 019), whichever of
  items 27 and 28 is built first.
- **Item 29** (change 045, spec accepted): its crash files in `filesDir/logs/`. If item 29 is not built, the zip
  simply has none.

### What the fork does today (checked at `f3e6f0b`)

- **Logout:** `E::LoggedOut` (`worker.rs` 4528) calls `on_logged_out` (4979), which ends calls and exports, runs
  `self.archive.clear()` (`archive.rs` 3086: every table, `meta` with `me_pn` and `me_name`, `drafts`, `outbox`,
  favorites), deletes `session.db`, the avatar and media caches, emits empty `Chats`, `Drafts` and `Outbox`, sets
  `LoggedOut` and calls `start_bot()`, which starts pairing at once.
- **`Command::Unlink`** (9323): `client.logout()`, logging a failed deregistration; with no client,
  `on_logged_out()` directly. The app learns nothing about whether the phone confirmed.
- **The archive's key** is kept by the app's `KeystoreSecretStore` through the bridge's `BridgeStore` (keyring);
  `archive::forget_archive_key(identity)` deletes it, and `archive_key_identity(path)` names it. `Archive::open`
  makes a new key for a new file. Its doc says never to call `forget_archive_key` while the archive exists.
- **`StartOverArchive`** is handled only before the archive opens (`run`, 997), for an unreadable archive.
- **Profile:** `SetProfile` (`set_profile`, 4907) and `SetProfilePicture` (8183) answer only with `Event::Error`
  strings, some holding the library's error text; success comes back as `ProfileSaved` and a new `Event::Me`.
- **Keep chats archived:** read at start (`archive.unarchive_chats()`, 1054) and on
  `UnarchiveChatsSettingUpdate` (4865) into `phone_unarchive_chats`; no event carries it.
- **Proxy:** `proxy::Proxy::parse` gives the user-facing messages; `proxy::configure` sets the global setting;
  `SetProxy` configures and restarts the bot.
- **Sends while not connected** are queued in the outbox and sent at the next connection.

### Fork requirements

One fork pull request on `Mrunal-Shah7/zapfast`, branch `android-core`, made by the owner from their computer
(CLAUDE.md: core changes go in the fork's clone by pull request; "Bundle core changes": this item's only fork change),
cut after the fork pull requests of earlier items merged when this item is built ("Concerns"). This repository moves
its submodule pointer once, in the bridge pull request. The fork's checks are its CI on a pull request to
`android-core` plus CLAUDE.md's `cargo test --locked --no-default-features --features core` in `core/zapfast`.

1. **A logout keeps local data.**
   - `on_logged_out` is split. **`fn end_session(&mut self)`** keeps what belongs to the link: ending calls and
     exports, the generations and sessions it bumps today, the pairing fields (`qr`, `pair_code`, ttls,
     `pairing_phone`), `set_syncing(false)`, the privacy reads, `withheld_pages`, `early`, and deleting `session.db`
     with its `-wal`, `-shm` and `-journal`. **`fn forget_account(&mut self)`** keeps the rest of today's resets
     (`archive.clear()`'s callers, `lid_to_pn`, `contacts`, `me_pn`, `me_lid`, `me_name`, `me_about`, the caches'
     folders, the favorites, `phone_unarchive_chats`, the empty `Chats`, `Drafts`, `Outbox` events) and is called
     only by the wipe (requirement 3). `on_logged_out` becomes: `end_session()`, then **the outbox rule**, then
     `self.kept = self.me_pn.clone()`, `emit(Event::KeptChats(self.kept.clone()))`, `set_status(LinkStatus::LoggedOut)`;
     it no longer calls `start_bot()`.
   - **The outbox rule:** for each row of `archive.outbox()`, `archive.set_status(chat, id, Delivery::Failed, now)`
     and `archive.dequeue(chat, id)`, then `emit_chat` for each chat touched and `emit(Event::Outbox(vec![]))`;
     `outbox_sending = None`. Drafts stay. One log line: "logout: kept chats, n not sent".
   - The test-only callers of `on_logged_out` (15679 and the other `*_cannot_cross_account_sessions` tests) keep
     their meaning: they call `end_session()` where they test session counters and `forget_account()` where they
     test that the account is gone.
2. **Kept chats as a state.**
   - Worker field `kept: Option<String>` (the kept archive's number, `me_pn`). In `run`, after the archive opens:
     `kept = (!dirs.session_db().exists() && archive.meta("me_pn")?.is_some()).then(...)`. With `kept` set, the
     worker loads the archive as today (chats, drafts, starred, search are served from it), emits
     `Event::KeptChats(Some(number))` and `LinkStatus::LoggedOut`, and does not call `start_bot()`. With no archive
     content (`me_pn` none), it starts as today.
   - **`Command::StartPairing`** (new): with `kept` set and no client, calls `start_bot()` (pairing; `Unlinked { qr,
     .. }` follows as today); otherwise ignored. `Command::Reconnect` while `kept` is set and no client is ignored
     with the log line "kept chats: reconnect ignored", so the service's watchdog and network reconnects cannot start
     pairing.
   - **Refusals:** `fn reaches_whatsapp(command: &Command) -> bool` names every `Command` variant (no wildcard, so a
     new variant must be classified). With `kept` set, a command for which it is true is not run: a send
     (`SendText`, `SendUpload`, `Forward` and the other variants that end in `queue_outgoing` or a library send)
     emits `Event::SendRefused { reason: Refusal::Unlinked, .. }` with the unsent content as today's refusals do,
     and never reaches the outbox; any other emits `Event::NotLinked { what: NotLinkedWhat }` (a small enum:
     `Change`, `Download`, `Profile`, `Call`) and nothing else. Reads of the archive, `LoadStorageStats`,
     `ClearMediaCache`, `SetProxy`, `SetOnline`, `SetHistoryPrefetch` (stored, used once linked),
     `StartPairing`, `WipeLocalData`, `Shutdown` and the internal answer commands are false. `Refusal::Unlinked`
     is new (`backend.rs` 1796).
   - **The same number links again:** on the first `Connected` after `StartPairing` with `kept` equal to the new
     link's `me_pn`, `kept = None`, `emit(Event::KeptChats(None))`, and the worker carries on with the archive. The
     first sync's replay is the library's as on any link.
3. **`WipeLocalData`.**
   - `Command::WipeLocalData`: refused while a session exists or `client` is some, with
     `Event::LocalDataWiped { ok: false, refused: true }` and nothing changed. Otherwise:
     1. `let identity = archive_key_identity(&dirs.archive_db())`; `let old = std::mem::replace(&mut self.archive,
        Archive::in_memory()?)` and drop `old`, so no connection holds the file;
     2. `forget_archive_key(&identity)` (its doc gains: "or when the archive is being wiped, after its connection is
        closed"); if this fails, `LocalDataWiped { ok: false, refused: false }` and stop, with the in-memory archive
        in place until the next start;
     3. delete `archive.db` with `-wal`, `-shm`, `-journal`, `session.db` likewise, and the media and avatar cache
        folders; each failure is logged by kind and the step goes on;
     4. `self.archive = Archive::open(&dirs.archive_db())` in `spawn_blocking` (a new file and a new key);
     5. `forget_account()`; `kept = None`; `emit(Event::KeptChats(None))`;
     6. `LocalDataWiped { ok, refused: false }`, `ok` false if step 3 or 4 failed; with `ok`, `start_bot()`.
   - A wipe interrupted after step 2 leaves files no key opens: the next start's `Archive::open` fails as today and
     `StartOverArchive` (unchanged) sets it aside.
4. **Another number.** On the library's pair-success event (the first `Connected` after `StartPairing`), when `kept`
   is some and the new `me_pn` differs, the worker calls `client.logout()` before handling any sync event (sync
   events that arrive first are dropped with "kept chats: sync of another number dropped"), keeps the archive and
   `me_pn` as they were, and emits `Event::OtherNumber` (no number in the event: the app has the new one from the
   pairing screen) and `KeptChats(Some(kept))`. The archive's meta is never written with the new number.
5. **`RemoveProfilePicture`:** `client.profile().remove_profile_picture()` (the library at `719f294`), answered like
   requirement 6.
6. **Typed answers.**
   - `Event::ProfileAnswer { change: ProfileChange, outcome: ProfileOutcome }`, `enum ProfileChange { Name, About,
     Picture, RemovePicture }`, `enum ProfileOutcome { Saved, Offline, Refused }`, emitted by `set_profile` (one per
     field sent), `SetProfilePicture` and `RemoveProfilePicture`, beside today's `Event::Error` for the desktop.
     `Refused` carries no text; the library's error is logged by kind only.
   - `Event::UnlinkAnswer { phone_confirmed: bool }`: from `Command::Unlink`, true when the deregistration
     succeeded, false when it failed or there was no client.
   - `Event::PhoneKeepsChatsArchived(Option<bool>)`: `phone_unarchive_chats.map(|u| !u)`, emitted after the start
     read, on `UnarchiveChatsSettingUpdate`, and `None` from `forget_account()`.
7. **Tests** (in `worker.rs`'s test module, on its `receipt_tests::worker()` helper): a logout keeps chats, drafts,
   stars, `me_pn` and the caches, empties the outbox into `Failed` rows and starts no pairing; a start with an
   archive and no session reports `KeptChats` and `LoggedOut` and starts no pairing; `Reconnect` while kept is
   ignored; `StartPairing` starts it; a send while kept is refused `Unlinked` and the outbox stays empty; every
   `reaches_whatsapp` command is refused; the same number clears `kept`; another number logs out, drops its sync
   and leaves the archive's rows and meta unchanged; `WipeLocalData` while linked is refused; a wipe forgets the key
   before deleting the file (a fake keyring store records the order), leaves a new key and an empty archive, and
   reports failures; `ClearMediaCache` leaves the archive; `ProfileAnswer` for each change and outcome;
   `UnlinkAnswer` both ways; `PhoneKeepsChatsArchived` at start, on update and on a wipe. No test holds a real
   number or name.

### Bridge contract (`rust/zapfast-ffi/src/`)

- **`api.rs`:**
  - `CoreConfig` gains `proxy: String` (empty for none) and `history_prefetch: bool`.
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
  - `ZapCore` gains `fn archive_bytes(&self) -> u64` (the sizes of `archive.db` and its `-wal`, read from the
    bridge's `AccountDirs`; 0 when missing) and a free function `#[uniffi::export] fn check_proxy(address: String) ->
    Option<String>` (`zapfast::proxy::Proxy::parse`'s message, `None` when it parses).
  - `Debug` arms for the new variants print no number, name, About or proxy text.
- **`core.rs`:** `spawn` calls `zapfast::proxy::configure(&config.proxy)` before `Backend::spawn`, so the first
  connection uses it, and sends `SetHistoryPrefetch { on: config.history_prefetch, focused: None }` as its first
  command.
- **`map.rs`:** the new commands map one to one; `Event::Me` gives both `Account` and `Profile`; the new events map
  one to one; `Refusal::Unlinked` maps to `FfiRefusal::Unlinked`. `SetProfile`, `SetProfilePicture`,
  `SetHistoryPrefetch`, `Unlink`, `SetProxy`, `LoadStorageStats`, `ClearMediaCache` and `StorageStats` leave the
  not-exposed lists. `Relink`, `RemoveAccount`, `StartOverArchive`, `SetKeepChatsArchived` stay there, with the
  reason in the doc comment (spec "Bridge").
- **`logging.rs`, the core's log file:**
  - `init(level, logs_dir)` installs one `log::Log`, `Tee`, that writes each record to `android_logger`'s
    `AndroidLogger` with today's filter and, when it passes `filter(LogLevel::Info)` (the release filter, in every
    build), to `RingFile`.
  - `RingFile` appends the redacted line (`redacted(...)`, today's) with a timestamp to `logs_dir/core.log`; after
    each 1,000 lines past 5,000 it rewrites the file with the last 5,000 (a temporary file, then a rename). It holds a
    `Mutex` and never panics: a write failure turns it off for the process with one logcat warning.
  - `logs_dir` is `files_dir/../logs` as the app passes it: `CoreConfig` gains `logs_dir: String`
    (`filesDir/logs`).
- **`tests.rs`:** each new mapping both ways; `Me` to both events; the not-exposed list no longer names the exposed
  commands; `check_proxy` with the spec's examples and a bad one; `archive_bytes` on a temporary folder; `RingFile`
  keeps 5,000 lines, writes only release-level lines in a debug-level logger, redacts a fixture line holding a JID,
  a long number and a base64 blob, and survives an unwritable folder.

### The model types (`:core:model`)

`main/` of `core/model`, files new unless named:

- `Settings.kt`: `enum ThemeChoice { Light, Dark, System }`; `data class Appearance(theme: ThemeChoice =
  System, amoled: Boolean = false, doodle: Boolean = true, enterSends: Boolean = false)`; `enum DownloadWhen {
  Always, WifiOnly, Never }`; `enum DownloadKind { Photos, VoiceNotes, AudioFiles, Videos, Documents }`; `data class
  DownloadRules(val rules: Map<DownloadKind, DownloadWhen>)` with `DEFAULT` (Photos and VoiceNotes `Always`, the
  rest `WifiOnly`, spec "Storage & data"); `data class ProxySetting(val address: String, val user: String, val
  hasPassword: Boolean)`.
- `Profile.kt`: `data class OwnProfile(val number: String?, val name: String?, val about: String?)`; `enum
  ProfileChange { Name, About, Picture, RemovePicture }`; `enum ProfileOutcome { Saved, Offline, Refused }`; `data
  class ProfileAnswer(change, outcome)`.
- `LocalData.kt`: `sealed interface LocalData { object Unknown; object Linked; data class Kept(val number: String) ;
  object Empty }` (Unknown until the core's first report); `enum WipeResult { Done, Failed, Refused }`; `data class
  StorageUsage(photos: Long, videos: Long, stickers: Long, other: Long, chats: Long)` with `total`.
- `Composer.kt` (edited): `Writable` gains `Unlinked`.
- `Refusals` (edited where `SendRefusal` lives): a `Unlinked` reason.

### Bridge flows (`CoreBridge`, `RealCoreBridge`, `FakeCoreBridge`)

- New on `CoreBridge`: `val profile: StateFlow<OwnProfile?>`; `val profileAnswers: SharedFlow<ProfileAnswer>`; `val
  localData: StateFlow<LocalData>`; `val otherNumber: SharedFlow<Unit>`; `val wipes: SharedFlow<WipeResult>`;
  `val unlinkAnswers: SharedFlow<Boolean>`; `val phoneKeepsArchived: StateFlow<Boolean?>`; `val notLinked:
  SharedFlow<NotLinkedWhat>`; `val storage: SharedFlow<StorageAnswer>` (`StorageAnswer(token, stats?, cleared)`);
  `fun archiveBytes(): Long`; `fun checkProxy(address: String): String?`.
- `localData`: `KeptChats(Some)` gives `Kept(number)`; `KeptChats(None)` gives `Linked` while the link is
  `Connected` or connecting, and `Empty` after a `LocalDataWiped { ok = true }` or on a first start with no archive
  (`Unlinked` with no `KeptChats` report yet).
- **The rule in `onLink` changes** (spec "Bridge"): `Unlinked` and `LoggedOut` no longer set `mutableChats` to null
  or call `forgetPeople()`. That happens on `LocalDataWiped { ok = true }` and when `localData` becomes `Empty`. The
  comment becomes "Chats are dropped only after a wipe (spec 044); kept chats stay readable."
- `stop()` resets the new state flows beside today's resets; `localData` goes back to `Unknown`.
- `CoreLauncher` passes `proxy`, `historyPrefetch` and `logsDir` in `CoreConfig`, read from the stores below with a
  bounded `runBlocking` read at start (each DataStore read is one small file; the launcher already runs off the
  main thread in the service).
- `FakeCoreBridge` gains every flow with setters, and records the new commands for tests.

### ZapFast setting stores (`:core:data`, `data/settings/`)

Each is a typed DataStore in `filesDir/datastore/` (TRD T-19), with a `ReplaceFileCorruptionHandler` giving the
default, and a read failure logged and answered with the default, as `LinkedStore` does.

| Store | File | Holds |
|---|---|---|
| `AppearanceStore` | `appearance.pb` | `Appearance`, four bytes (`AppearanceSerializer`) |
| `NotificationPrefsStore` | `notifications.pb` | `showPreviews: Boolean`, default true |
| `DownloadRulesStore` | `downloads.pb` | `DownloadRules`, one byte per kind |
| `HistoryStore` | `history.pb` | `fetchOlder: Boolean`, default false |
| `ProxyStore` | `proxy.pb` | `ProxySetting` without the password; the password in `ProxySecret` |
| `QuickReplyStore` | `quick_replies.pb` | up to four edited texts, an absent one meaning item 25's preset |

- `ProxySecret`: `interface ProxySecret { fun get(): String?; fun set(value: String); fun delete() }`,
  `KeystoreProxySecret` over `KeystoreSecretStore(File(noBackupFilesDir, "proxy"), "zapfast_proxy")`, as item 19's
  GIPHY key. `ProxyStore.setting(): String` builds the core's setting: `scheme://user:password@host:port` with user
  and password percent-encoded, or the bare address; empty when off.
- None of these is cleared by a logout or a wipe (spec: ZapFast settings stay).

### Repositories (`:core:data`)

- **Slice A, `data/settings/ProfileRepository.kt`:**
  - `val profile: StateFlow<OwnProfile?>` from the bridge.
  - `suspend fun setName(name: String): ProfileOutcome` and `setAbout(about: String)`: refuses blank names and
    lengths over 25 and 139 code points (`Invalid`, nothing sent); one change in flight per field, a second waits for
    the first answer (spec "Two changes at once"); sends `SetProfile` and waits for the matching `ProfileAnswer`
    up to 30 seconds, else `Refused`. While `localData` is `Kept`, answers `Offline` with nothing sent.
  - `suspend fun setPhoto(bitmap: Bitmap): ProfileOutcome`: `ProfilePhoto.encode(bitmap)` (below), then
    `SetProfilePicture`; `removePhoto()` sends `RemoveProfilePicture`; the same wait.
  - `ProfilePhoto.encode`: scales the square to at most 640 px a side, draws it into a new `ARGB_8888` bitmap and
    compresses to JPEG at quality 85, so no source metadata can be copied; refuses a non-square bitmap.
- **Slice B, `data/settings/AppearanceRepository.kt`:** `val appearance: StateFlow<Appearance>` (eagerly started in
  `@ApplicationScope` with the default, so the first frame has it) and one setter per field. Change 024's theme
  reads it in part 2. `val phoneKeepsArchived` passes the bridge's flow.
- **Slice C:** item 16's `MessageNotifications` takes `showPreviews` from `NotificationPrefsStore`: false builds
  every message notification as its existing `redacted` public version (Reply and Mark as read kept), on top of
  item 23's lock-screen rule. Item 25's `QuickReplies.presets` becomes `val replies: StateFlow<List<String>>` (the
  store's texts over the four presets) with `edit(index, text)` (1 to 120 characters, not blank) and `reset()`.
- **Slice D:**
  - `data/settings/StorageRepository.kt`: `suspend fun usage(): StorageUsage?` sends `LoadStorageStats` with a new
    token and waits for its answer (10 seconds), adding `bridge.archiveBytes()` as `chats`; `suspend fun clear():
    Long?` sends `ClearMediaCache` and answers the bytes freed (before minus after), cancelling running downloads
    through item 12's `MediaRepository.cancelAll()` first (spec "Clear cache while a download runs").
  - Item 12's `AutoDownload.allows(kind, sizeBytes, network)` gains `rules: DownloadRules`: the kind's rule decides
    between metered and unmetered networks; the 64 MiB limit, roaming, Data Saver, the on-screen rule and the cancel
    on a network change stay as they are. Stickers keep their built rule. `MediaRepository` reads the rules from
    `DownloadRulesStore`.
  - `HistoryRepository`: `setFetchOlder(on)` stores and sends `SetHistoryPrefetch`; the start value goes in
    `CoreConfig`.
- **Slice E, `data/link/`:**
  - `LinkedDeviceRepository`: `relink()` sends `Reconnect` (spec: Relink is the core's `Reconnect`); `suspend fun
    unlink(wipe: Boolean): UnlinkResult` sends `Unlink`, waits for `UnlinkAnswer` (30 seconds) and `localData`
    becoming `Kept`, then with `wipe` calls `wipe()`; `UnlinkResult(phoneConfirmed, wipe: WipeResult?)`. Before
    `Unlink` it hangs up item 25's call and stops item 27's export through their existing stop functions (spec
    "Unlink while a call or a chat export runs").
  - `suspend fun wipe(): WipeResult` sends `WipeLocalData` and waits for `LocalDataWiped` (60 seconds, else
    `Failed`); `Done` then runs `WipeCleaners` (below). `fun linkAgain()` sends `StartPairing`.
  - `KeptChatsGuard`: `val readOnly: StateFlow<Boolean>` (true while `localData` is `Kept`); `writable()` gains a
    `readOnly` argument, first in its `when`: `Writable.Unlinked`. Item 15's `ShareIntake` and `LinkRouter` open the
    chat with nothing queued while `readOnly`, and its "Sent" confirmation is not shown (spec "Shares and links").
  - `OtherNumberNotice`: holds the last `otherNumber` event until `linkAgain()` or `wipe()`, for part 2's dialog and
    for "Before part 2".
  - `ViewChatsGate`: `suspend fun open(): Boolean`: with `DeviceSecurity.hasScreenLock()`, asks item 23's
    `Authenticator` each time and answers its result; without a screen lock, true and `noScreenLock = true` for the
    line (spec question 5). Part 1 holds the rule; part 2's "Device unlinked" calls it.
- **Slice F, `data/settings/ProxyRepository.kt`:** `fun check(address, user, password): ProxyError?` (empty address,
  a password with no user name: "Enter the user name too.", then `bridge.checkProxy`); `suspend fun save(...)` stores
  and sends `SetProxy` with the built setting; `turnOff()` stores off, deletes the secret and sends `SetProxy("")`.
- **Slice G, `data/diagnostics/`:**
  - `ZapLog`, `LogRing`, `Redactor`: see "Logging and the log file".
  - `DiagnosticsExporter`: `suspend fun build(): File?` writes `cacheDir/diagnostics/zapfast-diagnostics.zip` with
    `zapfast.log` (`LogRing`'s last 5,000 lines), `core.log` (the bridge's file, run through `Redactor` again),
    the newest five `crash-*.txt` from `filesDir/logs/` (item 29's, run through `Redactor`), and `device.txt`
    (Android version, model, ABI, ZapFast version name and code, core commit, library revision, the connection state
    and since when, "Proxy: on" or "off", the battery state). Nothing else is opened: the zip writer takes only those
    four sources by path. `fun sweep()` deletes files in `cacheDir/diagnostics/` older than an hour and is called at app
    start and after each share.
  - `ConnectionDetails`: the state and since when, proxy on or off, battery restricted or not, the two revisions
    (from `BuildConfig` fields that the build writes from the submodule's commit and `Cargo.lock`'s library rev).
- **`WipeCleaners`:** one place that runs every earlier item's account clean-up after a wipe ("Earlier items' code").

### Earlier items' code

Pieces that today clear account data on `Unlinked` or `LoggedOut` keep what belongs to the account until a wipe.
What belongs to the session (calls, ringing, typing, presence, notifications) still goes at a logout.

| Item | Piece | Today | After part 1 |
|---|---|---|---|
| bridge (015) | `onLink`: `mutableChats = null`, `forgetPeople()` | on `Unlinked`/`LoggedOut` | on a wipe |
| 15 (030) | `ShortcutPublisher` clean-up | on unlink | on a wipe; kept chats keep their shortcuts |
| 16 (031) | notifications withdrawn | on `LoggedOut` | unchanged |
| 19 (034) | `ExpressionsCleaner` (favorites, recent, the bridge's GIF maps) | on `Unlinked`/`LoggedOut` | on a wipe; the GIF maps that `stop` empties stay as they are |
| 23 (038) | `lockedChats` reset | on `Unlinked`/`LoggedOut` | on a wipe, so locked chats stay hidden in View chats |
| 25 (040) | the live call, ringing and phone-only notices | on `Unlinked`/`LoggedOut` | unchanged |
| 25 (040) | `CallDeletions.clear()` | on unlink | on a wipe |

Each moved clean-up registers with `WipeCleaners` instead of watching `bridge.state`, and its test changes from "on
unlink" to "on a wipe, not on a logout".

### Logging and the log file

- **`ZapLog`** (`:core:model`, `model/log/ZapLog.kt`, pure Kotlin): `object ZapLog { fun i(msg: String); fun w(msg:
  String); fun e(msg: String); fun d(msg: () -> String); var sink: LogSink }` with `fun interface LogSink { fun
  write(level: Int, msg: String) }`, the tag always `zapfast`. The default sink writes nothing (JVM tests).
- **`AndroidLogSink`** (`:core:data`): writes to `android.util.Log`, and for info and above to `LogRing`;
  debug goes to Logcat only when `BuildConfig.DEBUG`. `ZapFastApplication.onCreate` installs it first.
- **`LogRing`**: appends `Redactor.redact(line)` with a timestamp to `filesDir/logs/zapfast.log` on one background
  thread (a `Channel` with 1,000 slots, dropping the oldest when full, never blocking a caller); rewrites to the last
  5,000 lines after every 1,000 past 5,000, as the core's `RingFile`.
- **`Redactor`**: removes JIDs (`\S+@(s\.whatsapp\.net|g\.us|lid|broadcast|newsletter|c\.us)`), runs of 7 or more
  digits with optional `+`, spaces or dashes, base64 runs of 24 or more characters, URLs with a scheme (which covers
  proxy addresses with their credentials), 32-character key-like runs (the GIPHY key's form) and 8-character pairing
  codes (`[A-Z0-9]{4}-[A-Z0-9]{4}`), each replaced by `[…]`.
- **The mechanical step:** every `android.util.Log` call in the app's modules becomes `ZapLog`, and detekt's
  `ForbiddenMethodCall` forbids `android.util.Log.*` outside `AndroidLogSink` (question 1). Earlier plans that
  name `android.util.Log` keep their words; their lines go through `ZapLog`.
- Part 1's own lines, prefix per piece: `profile: saved Name`, `storage: cleared`, `link: unlink, phone confirmed`,
  `link: wipe Done`, `link: other number`, `proxy: on` / `off`, `diagnostics: built 4 files`. No number, name, About,
  address or text.

### The licences list

- **Android:** the AboutLibraries Gradle plugin (`com.mikepenz.aboutlibraries.plugin`, a new catalog entry) on
  `:app`, writing its JSON into the app's resources at build, with licence texts; only its `core` library at
  runtime, not its UI (question 2).
- **Rust:** `cargo about generate` over `rust/zapfast-ffi` with a small `about.toml` (accepted licences) and a JSON
  template, run by the existing `cargo-ndk` Gradle task before packaging, writing `assets/licences-rust.json`.
- `LicenceRepository` (`:core:data`) reads both into one sorted list of `Licence(name, version, licence, text)`.
- A unit test checks that both files are present in a release build's assets and that a known crate (`uniffi`) and a
  known library (`androidx.core`) are listed (spec AC-34's build check).

### Files that change

| File | Change |
|---|---|
| `core/zapfast` (submodule) | moved once to the fork's merged change ("Fork requirements") |
| `rust/zapfast-ffi/src/api.rs`, `core.rs`, `map.rs`, `logging.rs` | edited: the contract, the start settings, the log file |
| `rust/zapfast-ffi/src/tests.rs` | edited: the tests above |
| `rust/zapfast-ffi/about.toml`, `about.hbs` | new: the Rust licences |
| `android/core/model/main/.../core/model/Settings.kt`, `Profile.kt`, `LocalData.kt`, `log/ZapLog.kt` | new |
| `android/core/model/main/.../core/model/Composer.kt`, the refusal type's file | edited: `Writable.Unlinked`, the `Unlinked` refusal |
| `android/core/bridge/main/.../core/bridge/CoreBridge.kt`, `RealCoreBridge.kt`, `CoreLauncher.kt`, `SettingsMappers.kt` (new) | edited: the flows, `onLink`, the start settings |
| `android/core/testing/main/.../core/testing/FakeCoreBridge.kt`, `FakeProxySecret.kt` (new) | edited and new |
| `android/core/data/main/.../core/data/settings/` `AppearanceStore.kt`, `NotificationPrefsStore.kt`, `DownloadRulesStore.kt`, `HistoryStore.kt`, `ProxyStore.kt`, `ProxySecret.kt`, `QuickReplyStore.kt`, `ProfileRepository.kt`, `ProfilePhoto.kt`, `AppearanceRepository.kt`, `StorageRepository.kt`, `HistoryRepository.kt`, `ProxyRepository.kt`, `LicenceRepository.kt` | new |
| `android/core/data/main/.../core/data/link/` `LinkedDeviceRepository.kt`, `KeptChatsGuard.kt`, `OtherNumberNotice.kt`, `ViewChatsGate.kt`, `WipeCleaners.kt` | new |
| `android/core/data/main/.../core/data/diagnostics/` `AndroidLogSink.kt`, `LogRing.kt`, `Redactor.kt`, `DiagnosticsExporter.kt`, `ConnectionDetails.kt` | new |
| `android/core/data/main/.../core/data/Writable.kt`, `media/AutoDownload.kt`, `MediaRepository.kt` | edited: `Unlinked`; the rules |
| items 15, 16, 19, 23, 25's pieces in "Earlier items' code"; item 16's `MessageNotifications.kt`; item 25's `QuickReplies.kt` | edited |
| `android/core/data/main/.../core/data/DataModule.kt` | edited: `@Binds` for each interface |
| `android/app/main/.../ZapFastApplication.kt`, `android/app/build.gradle.kts`, `android/gradle/libs.versions.toml`, `src/main/res/xml/media_paths.xml` | edited: `ZapLog`'s sink, the sweep, the licences plugin, the revisions' `BuildConfig` fields, `<cache-path name="diagnostics" path="diagnostics/" />` |
| `android/config/detekt/detekt.yml` | edited: `ForbiddenMethodCall` for `android.util.Log` |
| every module's `android.util.Log` call | edited: `ZapLog` (mechanical) |
| tests: `SettingsTest` (model), `AppearanceStoreTest`, `DownloadRulesStoreTest`, `ProxyStoreTest`, `QuickReplyStoreTest`, `ProfileRepositoryTest`, `ProfilePhotoTest`, `StorageRepositoryTest`, `HistoryRepositoryTest`, `LinkedDeviceRepositoryTest`, `KeptChatsGuardTest`, `ViewChatsGateTest`, `WipeCleanersTest`, `ProxyRepositoryTest`, `RedactorTest`, `LogRingTest`, `DiagnosticsExporterTest`, `LicenceRepositoryTest` | new |
| tests of the edited pieces (`RealCoreBridgeTest`, `WritableTest`, `AutoDownloadTest`, `MediaRepositoryTest`, `MessageNotificationsTest`, `QuickRepliesTest`, `ShareIntakeTest`, `LinkRouterTest`, the clean-up tests in the table) | edited |
| `CLAUDE.md`, `docs/system-review/01-…`, `02-…`, `08-…`, `09-…`, `10-platform.md`, `docs/changes/044-settings/build.md`, `docs/handover.md`, `docs/triage.md` | edited when built |

Migrations: none in the app (the stores are new files). The core's archive is unchanged; an archive cleared by a
logout before this change stays empty.

### Order of work

1. **The fork pull request** ("Fork requirements"), merged in the fork; the pointer moves in step 3's pull request.
2. **`ZapLog`, `AndroidLogSink`, `LogRing`, `Redactor`** and the mechanical step, with detekt's rule.
3. **Bridge and bridge flows, one checkpoint:** contract, start settings, log file, Rust tests; then the bindings,
   `RealCoreBridge`'s arms (its `when (event)` has no `else`), the `onLink` rule, `FakeCoreBridge`,
   `RealCoreBridgeTest`.
4. **Slice E data:** `LinkedDeviceRepository`, `KeptChatsGuard` with `writable()`, `OtherNumberNotice`,
   `ViewChatsGate`, `WipeCleaners` and the table's moves, and "Before part 2"'s Link screen change.
5. **Slices A and B data:** the model types, `ProfileRepository`, `ProfilePhoto`, `AppearanceStore` and repository.
6. **Slices C and D data:** previews, quick replies, `StorageRepository`, the download rules, history.
7. **Slices F and G data:** the proxy, `DiagnosticsExporter`, the licences.
8. **System reviews** describe the new contract; "Decided while building" holds any departure.

Each step leaves `cargo test`, detekt and the unit tests passing.

#### Before part 2

What the owner can see once part 1 is built, before any screen:
- A logout (the primary phone removes ZapFast) keeps the chats. The app goes to the Link screen as today; the Link
  screen sends `StartPairing` when it opens while `localData` is `Kept`, so a QR or code shows (question 3).
- Linking the same number again shows the kept chats at once, and the sync adds the rest.
- Linking another number ends at once; the Link screen shows "These chats belong to another number." in its existing
  error line, and the kept chats stay. Part 2's dialog then offers the wipe.
- Messages waiting at the logout show "Not sent" in their chats.
- Nothing else changes: no screen sets any new setting, so the stores give their defaults, which are the built
  behaviour.

### Risks

- **Classifying every command:** a command wrongly marked as not reaching WhatsApp would act while unlinked. The match
  names every variant, so a new one cannot slip through; the fork test sends each `true` command while kept. Riskiest
  step: 1.
- **A wipe on a full or busy disk** leaves files the key no longer opens; the next start sets them aside through
  today's `StartOverArchive`. Noticed by `LocalDataWiped { ok: false }` and the spec's message.
- **Another number's first sync** may begin before the pair-success event in some library versions; the worker drops
  every sync event while `kept` differs, logged, and the fork test checks the archive afterwards.
- **The log file's cost:** writes go through one background thread with a bounded queue; a flood drops the oldest
  lines rather than slowing the app. `LogRingTest` checks 20,000 lines in a burst.
- **The mechanical step** touches every module's logging; it changes no behaviour, and detekt keeps it complete.
- **Fork pull request order:** every earlier item's fork change touches `backend.rs`'s lists and the worker's match;
  this one rebases on those merged first ("Concerns").

### Proof

| Criterion | Shown by |
|---|---|
| AC-4, AC-5 | `ProfileRepositoryTest` (saved, offline, refused, no answer in 30 s, a second Save waiting, kept chats, limits) |
| AC-6 | `ProfilePhotoTest` (640 px, square only, no metadata in the output's bytes), `ProfileRepositoryTest` |
| AC-7 | fork test (requirement 5), `ProfileRepositoryTest` |
| AC-9 (store) | `AppearanceStoreTest` (each field, a corrupt file, survives a new instance) |
| AC-11 (data) | fork test (requirement 6), `RealCoreBridgeTest` |
| AC-12 | item 16's `MessageNotificationsTest` with previews off |
| AC-14 (data) | `QuickRepliesTest`, `QuickReplyStoreTest` |
| AC-15, AC-16 (data) | `StorageRepositoryTest` (usage with the archive's bytes, clear and bytes freed, downloads cancelled), fork test that the archive survives |
| AC-17 | `AutoDownloadTest` (kind × rule × network × size, Data Saver, roaming) |
| AC-18 | `HistoryRepositoryTest`, `RealCoreBridgeTest` (`CoreConfig` and the first command) |
| AC-20 | `LinkedDeviceRepositoryTest` (`Reconnect` sent, nothing else) |
| AC-21, AC-22, AC-24 | fork tests (requirements 1 and 2), `RealCoreBridgeTest` (chats kept after `LoggedOut`, `localData` after a restart), `WipeCleanersTest` (nothing cleared on a logout) |
| AC-23 (data) | fork test (`reaches_whatsapp` refusals), `KeptChatsGuardTest`, `WritableTest` |
| AC-23a (data) | `ViewChatsGateTest` (screen lock: asks each time, cancel; none: opens with the line) |
| AC-25 | `ShareIntakeTest`, `LinkRouterTest` while kept |
| AC-26, AC-27, AC-28 | fork tests (requirement 3, the key's order with a recording keyring store), `LinkedDeviceRepositoryTest` (failed, refused, no answer), `WipeCleanersTest` |
| AC-29 (data) | fork test (requirement 4), `LinkedDeviceRepositoryTest` |
| AC-30 | `LinkedDeviceRepositoryTest` (`phoneConfirmed` false) |
| AC-31, AC-32 | `RedactorTest` (each pattern), `DiagnosticsExporterTest` (fixture logs holding fixture numbers, JIDs, a fixture key, a proxy address with a password: the zip's entries are the four names and none of the values appears; the sweep after an hour and at start), `tests.rs` (`RingFile`) |
| AC-33 (data) | `ProxyRepositoryTest` (wrong address, user name missing, saved, off), `ProxyStoreTest` (password only in the secret), `RealCoreBridgeTest` (`CoreConfig.proxy`) |
| AC-34 (build) | `LicenceRepositoryTest` and the assets check |

AC-1 to AC-3, AC-8, AC-10, AC-13, AC-19, AC-35 and the screen halves of the "(data)" rows are part 2's.

**Commands** (by the builder, in the owner's session): the fork's checks; the Rust checks in WSL (`rust/` and the
core's tests); then module first (`:core:model`, `:core:data`, `:core:bridge`, `:service` compile, detekt, unit
tests); then the full `spotlessCheck detekt lint test verifyRoborazziDebug` once.

**Hands-on (part 1)**, with the owner's go-ahead in that run (CLAUDE.md Safety: unlink and wipe): on the test phone
with a test account the owner names, remove ZapFast from the primary phone's Linked devices; check that the chats
are still there after a restart, that a message queued while offline shows "Not sent", then link the same number
again and check nothing was sent. No wipe on the owner's own account.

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
