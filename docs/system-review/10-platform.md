# 10. Platform

_2026-11-30. Made from the product documents and, for the scaffold (change 001, TR-002), from the code and a
run on the emulator; corrected after the drift check of the same day (change 002, TR-023); the core fork added
by change 003 (TR-024); the bridge minimum by change 004 (TR-025, 2026-12-01); the design system by change 005 (TR-027, 2026-12-02); the release pipeline by change 008 (TR-031, 2026-12-07). The
scaffold, the core fork, the bridge minimum and the design system exist: the rest of the bridge and the data layer are
still plans. Marks: see
[README.md](README.md)._

## Planned changes

| Change | Kind | What will change | Triage | State |
|---|---|---|---|---|
| [026-expressive-chat-list](../changes/026-expressive-chat-list/spec.md) | full | The shell fades between tabs; the emphasized type keeps the plain size | TR-053 | merged (PR 100) |
| [025-expressive-conversation](../changes/025-expressive-conversation/spec.md) | full | Shared components: message box cards that open smoothly, a press on the send button, the reaction pop; the shell uses the shared X axis | TR-052 | merged (PR 83) |
| [024-scheme-and-contrast](../changes/024-scheme-and-contrast/spec.md) | full | The app builds its own vivid scheme from the accent colour at the contrast setting; the contrast outline | TR-051 | merged (PR 61) |
| [023-expressive-foundation](../changes/023-expressive-foundation/spec.md) | full | Speed tokens, haptics in components, button wrappers and group, collapsing title, transitions, the debug sample host | TR-050 | merged (PR 47) |
| [020-expressive-overhaul](../changes/020-expressive-overhaul/spec.md) | full | Step 1 (merged, PR 41): DESIGN.md v1.1 decides every M3 Expressive feature; step 2a (change 023) builds the foundation (speed tokens, haptics in components with the haptics rule and `HapticsTest` rewritten, M3E buttons and groups, the collapsing title, transitions, a recording host on sample data); step 2b (change 024) the vibrant scheme from the system accent and the contrast outline | TR-045, TR-050, TR-051 | done: every step merged (PR 41 to PR 125) |
| [018-composer](../changes/018-composer/spec.md) (build order #10) | full | The bridge carries send, edit, draft, typing and link-preview commands; refusals, drafts, preview answers, writability and the blocklist | TR-042 | merged (PR 35) |
| Build order #1 | light | Scaffold: repository layout, Gradle modules, Rust workspace, lint and test commands, CI skeleton | TR-002 | merged (PR 2) |
| Build order #2 | full | Core fork `android-core`: feature `core`, builds for aarch64-linux-android (TRD §4) | TR-024 | merged (PR 5) |
| Build order #3 | full | FFI bridge minimum: `ZapCore`, events, Keystore secret store, bindings, the app shows the link status and requests a pairing code; core tests and an offline emulator job in CI (TRD §5, §12.2) | TR-025 | merged (PR 7) |
| [016-conversation](../changes/016-conversation/spec.md) (build order #9) | full | The bridge carries a chat's message pages, live message updates, older-history requests, mark-read, presence, typing and the read-receipts setting | TR-039 | merged (PR 33) |
| [019-media-receive](../changes/019-media-receive/spec.md) (build order #12) | full | The bridge carries attachment details, download and cancel, progress and outcome, and album pages; a fork change (in item 10's fork pull request) for cancel, the album's sender, caption and proportions, no re-upload for automatic downloads, and failure kinds; files stay in the core's cache folder | TR-043 | merged (PR 38) |
| Build order #4 | full | Design-system foundation: theme, AMOLED, Roboto Flex, shapes and morphs, motion, haptics, icons, the TRD §8.6 components, screenshot tests; the link screen moves onto the theme ([change 005](../changes/005-design-system/spec.md), TRD §8) | TR-027 | merged (PR 10) |
| Build order #5 | full | Connection service owns the core (starts and stops it); `Reconnect` in the bridge; the bridge's stop fixed (Problems #4); the fork's sleep check off on Android | TR-028 | merged (PR 12) |
| Build order #6 | full | The bridge passes the QR, sync progress and the owner's number; the fork restarts a dead pre-link session (TR-026), passes QR and code lifetimes and the code refresh, and names the device "ZapFast (Android)" ([change 007](../changes/007-onboarding/spec.md)) | TR-030 | building |
| [009-dev-resources](../changes/009-dev-resources/build.md) | light | Leaner disk and memory on the development machine; instrumented tests run locally on the OnePlus by USB (`scripts/phone-tests.ps1`), no local emulator; Gradle and WSL limits | TR-032 | merged (PR 14) |
| Build order #7 | full | The bridge carries the listed chats, changes, removals and typing, applying the desktop's list rules with the core's `Chat` helpers; a chat-list repository in `core:data`; the four-destination shell; pull-to-refresh and collapsing top bar wrappers in the design system; `SetOnline` while on screen; the core's log lines masked ([change 015](../changes/015-chat-list/build.md)) | TR-038 | merged (PR 28) |
| Build order #8 | full | Release pipeline: a release tag builds, start-up checks and publishes a signed arm64 APK with `SHA256SUMS` as a GitHub (pre-)release for Obtainium; version from the tag; CI reports the release size ([change 008](../changes/008-release-pipeline/spec.md), TRD §11.2) | TR-031 | merged (PR 16) |
| [022-message-actions](../changes/022-message-actions/spec.md) (build order #11) | full | The bridge carries react, star, revoke, delete for me, forward and its limit, pins with a duration, receipts and message times; one fork change for pin durations and a reported reaction failure | TR-049 | part 1 merged (PR 132, PR 133); building part 2 |
| [030-share-and-links](../changes/030-share-and-links/spec.md) (build order #15) | full | The bridge carries chat-link parsing, the number check, opening a chat, and invite preview and join; the manifest takes shares and links; launcher and sharing shortcuts | TR-057 | spec accepted; plan part 1 agreed (PR 60) |
| [033-search-and-starred](../changes/033-search-and-starred/spec.md) (build order #18) | full | The bridge carries global and in-chat search, the starred list, star and unstar, and loading history from a message; one fork change adds scopes, locked-chat exclusion and a cut flag to the global search | TR-060 | plan part 1 agreed; part 2 agreed |
| [045-states-accessibility-motion](../changes/045-states-accessibility-motion/spec.md) (build order #29) | full | Empty, loading, error and offline states, the crash-loop guard and fatal page, accessibility audit, motion review (PRD §10.5, §10.8, §10.9; TRD §14) | TR-073 | plan |
| [046-hardening](../changes/046-hardening/plan.md) (build order #30) | full | Hardening: Baseline Profile, Macrobenchmarks, 7-day soak, size check (NFR-1–8), v1.1.0 prepared | TR-074 | plan |
| TR-022 | light | detekt 1.23.8 → 2.x before Gradle 10 | TR-022 | open |
| [031-message-notifications](../changes/031-message-notifications/spec.md) (build order #16) | full | The bridge passes live incoming messages, a chat's unread messages for the notification and "read up to this message" (one fork pull request, two commands); a `:core:notifications` module, and mute, archive and lock state on item 15's known chats; Chats and Groups channels; conversation shortcuts for notified chats; a `<queries>` entry for the official app | TR-058 | spec accepted (PR 67); plan part 1 agreed |
| [036-contacts-and-new-chat](../changes/036-contacts-and-new-chat/spec.md) (build order #21) | full | The bridge carries profile photos, a person's About (one fork change, with a save result), saving a contact, the block list with its state, block and unblock, and a chat's media, documents and links | TR-063 | spec accepted |
| [039-updates-and-channels](../changes/039-updates-and-channels/spec.md) (build order #24) | full | The bridge passes followed channels to Updates and their posts to the feed (never to Chats), with mute, mark read, unfollow, page fetches, a count watch and their events; one fork change keeps channel details, server numbers and counts, fetches pages, watches counts and sends no receipts to channels; the nav bar's Updates dot | TR-067 | plan part 1 agreed |
| [037-groups](../changes/037-groups/spec.md) (build order #22) | full | The bridge carries group info, editing, admin actions, permissions, the invite link, join requests, New group and mentions; one fork change (created time, the share-link permission, join requests, typed edit and leave answers, settings in the create request) | TR-065 | spec accepted |

The order and what each item covers: [docs/README.md, "Build order"](../README.md#build-order).

## What it is for

What every feature stands on: the forked Rust core and its `android-core` patch set, the UniFFI bridge and `CoreBridge`, the Kotlin data layer, the Material 3 Expressive design system, the Keystore-backed archive key, logging and redaction, the build, CI and the release pipeline ([PRD §6](../../PRD.md#6-locked-decisions-decision-log) D-05, D-06, D-13, [§10](../../PRD.md#10-design-requirements-material-3-expressive), [§12](../../PRD.md#12-non-functional-requirements); TRD §1–§5, §8–§14).

## Who uses it, and where

- **People:** the owner, the only user ([PRD §4.1](../../PRD.md#41-user)).
- **Screens:** none of its own (00-Design-language is the token board) (reference PNGs: `docs/design/screens/<Name>-{dark,light}.png`; specs: [DESIGN.md §11](../design/DESIGN.md)).
- **Where it sits:** [PRD §13](../../PRD.md#13-milestones-and-release-plan) M0, M1, M8.
- **Code:** `rust/`, `scripts/`, `android/` (`app`, `build-logic`, `core:*`, `benchmark`), `.github/workflows/`. [code]

## How it works

- **Layout:** the TRD §3 tree exists: `rust/` (workspace: `zapfast-ffi` and `uniffi-bindgen`), `scripts/`,
  `android/` (Gradle 9.9.3; `build-logic` with five convention plugins; `app`; `core:model`, which holds
  `Product.APPLICATION_ID`, `CoreState` and `LinkStatus`; `core:bridge`; `core:data`; `core:designsystem`; `core:samples`; `core:testing`; `service`; `feature:onboarding`; and empty
  modules: 3 more `core:*`, 9 `feature:*`, `benchmark`), `.github/workflows/ci.yml`, and `core/zapfast`, a submodule of
  the fork. [observed]
- **Core fork:** `Mrunal-Shah7/zapfast`, branch `android-core` = upstream `main` (`3f16d3f`, 2026-11-30) plus 11
  commits, merged by two pull requests inside the fork ([change 003](../changes/003-core-fork/build.md)). The
  default (`desktop`) build is upstream's; `--no-default-features --features core` builds the library without
  the window, tray, title bar, dialogs, updater or the other desktop crates, for arm64-v8a and x86_64. The
  submodule pins a commit, never a branch tip. [code]
- **Core-only seams:** a `Waker` the embedder supplies (`core_waker.rs`); the folders are the embedder's
  (`AppDirs::under`); the archive key's store is whatever the embedder installed through `keyring-core`; the
  camera lists none on Android; the audio code stays (cpal), but on Android it lists and opens no device (`ask_sound` in
  `audio.rs`, change 048), because cpal aborts the app without an Android context. Items the
  backend shared with the window live in `shared.rs`, with a stand-in `app` for the core-only build. [code]
- **Versions:** all in `android/gradle/libs.versions.toml` (AGP 9.5.3, Kotlin 2.4.21, Compose BOM 2026.11.01, Hilt
  2.60.1); Rust 1.98.0 in `rust/rust-toolchain.toml`; NDK r30 pinned in `scripts/build-core.sh` and CI. [code]
- **SDK levels:** compileSdk 37.1, targetSdk 37, minSdk 31, set in `build-logic` (`ZapFastSdk`) for every module
  that uses the convention plugins; `benchmark` (a `com.android.test` module) repeats the same three values in its
  own build file. Compose 1.13 refuses compileSdk 37.0. [observed]
- **Native library:** `scripts/build-core.sh` (WSL or Linux) builds `libzapfast_ffi.so` with the core in it, with
  cargo-ndk, into `core/bridge/src/main/jniLibs/<abi>/` (cleared first) with the NDK's `libc++_shared.so` beside it
  (the core's H.264 codec is C++). It then builds the host library and generates the Kotlin bindings from it into
  `core/bridge/src/main/uniffi` (the release library has UniFFI's metadata stripped). `wsl-build-core.ps1` and the
  Gradle task `buildRustCore` call it from Windows; `checkCoreBuilt` stops a Gradle build when either folder is
  empty. Nothing generated is checked in. `rust/Cargo.lock` is seeded from the core's (one extra crate,
  `env_filter` 0.1.4). [observed]
- **Bridge:** `ZapCore.start(config, sink, secrets)` refuses a second start in the process, creates the folders,
  installs a `keyring-core` store that calls Kotlin's `SecretStore`, and spawns the core; one dispatcher thread
  (`zapfast-ffi-events`) drains the core's queue and calls `EventSink.onEvent` in order. `send` maps
  `FfiCommand` to the core's `Command` (`PairWithPhone` since change 004, `Reconnect` since change 006, `SetOnline`
  since change 015); since change 015 it also carries the listed chats, their updates and removals, and typing
  (`chats.rs`); since
  change 007 it passes the QR, the pairing code with its lifetime, the code refresh, the sync progress and the
  owner's number, and the fork sends `PairingLifetimes` before the `Unlinked` they belong to; since change 018 it
  carries `SendText`, `EditText`, `SaveDraft`, `Composing` and `FetchLinkPreview`, and passes on the drafts, the
  outbox, send refusals, edit failures, link cards, the link-preview setting and the blocklist (`map::events` can
  give two events for one: `BlocklistMapped` gives `Chats` and `Blocked`); `map.rs` matches every core command and event
  exhaustively, so a new upstream variant breaks the build. `shutdown(ms)` asks the core to stop and waits. [code;
  tested: Rust bridge tests]
- **Outbox (fork PR 5, change 018):** the core writes each text send to an outbox table and drains it in order when
  connected; offline sends wait there. Read-only chats refuse typed (`Refusal::ReadOnly`); a failed edit is
  `Event::EditFailed`. The same fork change carries item 12's download cancel (`Command::CancelDownload`) and album
  fields. Fork PR 6 then gave the Android link-preview client bundled roots (`webpki-root-certs`): reqwest's
  platform verifier needs a JVM handle on Android and aborted the app. [code; tested: fork tests, on the phone]
- **Media (change 019):** the bridge carries attachment details, `Download` and `CancelDownload`, progress and
  outcome, and album pages (`LoadAlbum`, `FfiEvent::Album`, from the core's `Event::ChatMedia`), mapped in
  `MediaMappers.kt`; debug forms hide names, captions and paths. Fork PR 7 made a cancel stop the transfer: each
  running download carries a stop flag that the core's `LimitedWriter` checks on every write, as whatsapp-rust
  streams on a blocking thread that aborting the task does not stop. Files stay in the core's cache folder.
  [code; tested: Rust `tests.rs`, fork `limited_writer_stops_once_cancelled`, `RealCoreBridgeTest`; observed on
  the phone, run 2026-12-21]
- **Message actions (change 022, part 1):** the bridge carries `React`, `SetStar`, `Revoke`, `DeleteForMe` and
  `LoadUntil`, and passes on a chat's starred ids, star changes and `HistoryUnavailable`, whose `missing` is read from one
  English sentence of the core; a test looks that sentence up in the core's source. `Account` has the profile name, a
  quote its mentions, and a message its `marker` ("[photo]"), a copy of the desktop's words that the core build leaves
  out. [code; tested: Rust `tests.rs`, `RealCoreBridgeTest`]
- **Lifecycle (change 006):** `RealCoreBridge` starts and stops the core on a one-at-a-time lifecycle dispatcher (IO
  threads), never the main thread; `stop` is suspending and leaves `Stopped`, or `Failed("The core did not stop in
  time")`; commands go through their own ordered dispatcher. The bridge exposes `Reconnect` too. [code; tested:
  RealCoreBridgeTest, StopTest]
- **CoreBridge and the key store:** `RealCoreBridge` (Hilt singleton, the only owner of the core) starts it on an
  IO thread with `files/zapfast` and `cache/zapfast`, Debug logging in debuggable builds, Info otherwise, and turns
  events into `state: StateFlow<CoreState>`, `errors: SharedFlow<String>`, `sync` and `ownNumber`; lifetimes and the
  refresh flag are attached to the `Unlinked` that follows them (change 007). `KeystoreSecretStore` wraps each
  secret with the Keystore key `zapfast_archive_wrap` (AES-256-GCM) into `noBackupFilesDir/keys/<service>-<user>.enc`.
  The archive is at `files/zapfast/state/accounts/1/`. [code; observed on the OnePlus]
- **Data layer (`core:data`, change 007 adds):** `LinkRepository` (state, errors, sync, own number, usable network,
  pairing request), `DataStoreAcknowledgmentStore` (`onboarding.pb`), `ConnectionStarter`, and `NetworkMonitor` with
  `ConnectionStatus`, both moved from `service`. [code; tested: AcknowledgmentStoreTest, LinkRepositoryTest,
  ConnectionStatusTest]
- **`ComposerRepository` (change 018):** sends only while the core runs; keeps an overlay of drafts the core has not
  confirmed yet; passes refusals to the open chat that claimed them, or appends the text to that chat's draft; notes
  when a message left the outbox; `writable(summary, blocked)` decides who can write. [code; tested:
  ComposerRepositoryTest, WritableTest]
- **`MessageActionsRepository` (change 022):** reactions, stars and deletes, outliving their screen. A star shows at once and
  goes back when 10 s pass with no confirmation; each confirmation starts the 10 s again. A delete for me waits in
  `removing` until the core removes the message. A refused delete for everyone is known only by the message coming back. One
  call reports at most one failure. A dropped connection clears nothing; unlinking does. `CopyText.kt`, `DeleteRules.kt`
  and `TextClipboard` hold the rules the screens will use. [code; tested: `MessageActionsRepositoryTest`, `CopyTextTest`,
  `DeleteRulesTest`, `TextClipboardTest`]
- **Sending a file (change 028):** `SendUpload` gives the core one file under an id of the app's own; `uploads` tells how far it
  is, that its message is about to come (`Stored`) and how it ended. In the core (fork PR 10) each ends once, as sent, cancelled
  or failed, whatever happens: a refusal, a cancel, a connection that stands still for two minutes, a sign-out, a chat that
  moves to its phone number, a message deleted while it is on its way. A message that did not go leaves the archive again. Only
  a core that stops tells nothing. `cancelUpload` shuts the upload's gate at once (`Uploads` in `core.rs`), not behind the
  commands before it. [tested: the core's `upload_tests`; Rust `send_upload_is_exposed_and_maps` and what follows it;
  `RealCoreBridgeTest.uploadEventsArePassedOn`, `.aCancelGoesStraightToTheCore`]
- **Voice notes across the bridge (change 029):** `CoreBridge.sendVoice` hands the core a recording as a file under an id of the
  app's own: the bridge reads it (`voice_file.rs`: WAV, mono 32-bit float at 48 kHz, in blocks, to the end of the file, since one
  cut short has old sizes in its header), the core encodes it and works out its waveform. It answers `Sent`, `Unreadable` or
  `NotRunning`; how the sending went comes over `uploads`, as for a file. `markPlayed` and `setVoiceSpeed` are commands; the speed
  comes back with the chat (`ChatSummary.voiceSpeed`), the waveform and whether it was played with the message (`VoiceFacts`).
  Nothing calls the three yet. [tested: the core's `upload_tests`; Rust `tests.rs`; `RealCoreBridgeTest`, `VoiceTest`]
- **Part 2's data (change 022):** the bridge adds `Forward`, `ForwardLimit`, `PinMessage`, `UnpinMessage`, `LoadPins`,
  `WatchReceipts` and `DeleteHere`, and their events. Reviews 03 and 04 have the screens.
  - `ForwardRepository`: the core names the copies of a forward once for each chat, in the `conversation` flow, so that this
    comes before their updates. A forward is over when no copy is on its way; its outcome is kept until the chat's screen takes
    it. No time limit.
  - `PinRepository`: active pins by chat, each taken off at its expiry; a pin or unpin is confirmed by `PinChanged` or by the
    list, else it failed after 10 s. An edited pinned message, or one back after a refused delete, asks for the list again.
  - `ReceiptsRepository`: the core follows one message at a time; whoever leaves stops it only while it is still theirs.
  - `MessageActionsRepository.deleteHere`: a message that failed goes from this phone alone, offline too. `ActionFailure.React`
    is the core's word that a reaction did not get through; it has put the earlier one back by then.
  - `ChatPicker`, `ChatSearch` and `PickerRows` are for forward and item 15's share sheet. [code; tested:
    `ForwardRepositoryTest`, `PinRepositoryTest`, `ReceiptsRepositoryTest`, `ReceiptsTest`, `ChatPickerTest`, `PickerRowsTest`]
- **Logging:** Rust logs to logcat under the tag `zapfast`; lines from the core's protocol stack are replaced by the
  core's own summaries (`zapfast::diagnostics`). [code; observed]
- **App:** `ZapFastApplication` starts nothing; the connection service (review 08) starts and stops the core;
  `MainActivity` hosts onboarding (review 01) and starts the service only after the risk acknowledgment or when
  linked (`shouldStartService`, change 007; change 004's link screen is gone). The debug APK (125 MB since change 008) carries the library
  for arm64-v8a and x86_64. [observed]
- **Design system (`core:designsystem`, change 005):** `ZapTheme(prefs, source)` resolves light or dark from the
  theme choice (System, Light, Dark; the app passes System until item 28), builds its own vivid scheme from the phone's
  accent colour at the phone's contrast setting (`VividScheme.kt`, change 024; seed `#00A884` where there is no accent,
  no colour where the accent has none), and applies AMOLED black when dark; previews and
  tests pass DESIGN §3.3's preview scheme through the same path. It provides `ZapTheme.state` (dark, AMOLED, reduced
  motion), follows "Remove animations" while running (expressive or standard motion scheme), and sets the system-bar
  icons from its result with no contrast scrim. Roboto Flex is bundled; `ZapTypography` sets every M3 style in it with
  DESIGN §4's values; `ZapType` holds ZapFast's own styles. `ZapShapes` is DESIGN §5.1's scale; bubble, hero and morph
  shapes follow §5.2–§5.3. Components (nav bar, bubble with swipe to reply and its meta line, composer, mic↔send,
  waveform, reaction pill, doodle background, shape avatar, connection banner, ongoing card, empty state; from change 022 the quick reactions, selection toolbar, sheets and choice dialog) draw from
  their inputs only. 141 Material Symbols Rounded icons are vendored (`wifi_off` and `error` added by change 007) (`third_party/SOURCES.md`); the font, icon and
  colour files come from `tools/*.mjs`. [code; tested; observed on the OnePlus for the theme]
- **Motion and buttons (change 023):** `zapSpatial` and `zapEffects` take a speed. `ZapButton`, `ZapIconButton` and
  `ZapTonalIconButton` spring their corners on press; `ZapButtonGroup` lets a pressed option widen as far as its
  neighbour's label allows. The large title's letters change in 64 steps with its size; under reduced motion they switch at
  the end. `rememberZapScreenTransitions` gives fade-through and the shared X axis to `NavDisplay`; a chat uses the axis
  (change 025), the four tabs the fade-through at the default speed (change 026). `ZapSmallFab` is the jump button.
  `ZapHero` is a screen's large shape, which turns into a circle under a finger; `zapStill` keeps content on its way from
  being tapped or read (change 027).
  [tested; observed on the OnePlus]
- **The sample host (change 023):** `SampleHostActivity` in `app`'s debug sources shows Chats, a conversation, Link, the
  viewer, the player and a motion page on `core:samples`, in the process `:sample`. It has no Hilt injection and starts
  neither the service nor the core. Its Chats page is the app's own shell, and with `--es do <event>` messages, reactions,
  a preview or a failure come to the open chat (change 025). Its page `onboarding` runs from Welcome to those chats
  (change 027). `scripts/motion-phone.ps1` records it with the phone offline.
  [tested: SampleHostTest;
  observed on the OnePlus]
- **Screenshot tests:** every module with the Compose convention gets Roborazzi on Robolectric (native graphics,
  SDK 35, a plain `Application`, 390 x 844 dp at density 2) and `core:testing`'s `captureZap`/`captureScreen`; images
  live in `src/test/snapshots/` and are an input of the test task. Images recorded on Windows verify on Linux in CI
  with the default comparison. [observed: PR 10's CI]
- **Format and static analysis:** Spotless with ktlint 1.8.0 (`android/build.gradle.kts`, rules in
  `android/.editorconfig`), detekt 1.23.8 on every module (`android/config/detekt/detekt.yml`; it runs its own Kotlin
  2.0.21, pinned in `android/build.gradle.kts`), Android lint. [code]
- **JDK:** `android/gradle/gradle-daemon-jvm.properties` makes the Gradle daemon run on JDK 21. [code]
- **Rust tests:** in `zapfast-ffi` (mapping, the chat list's rules, the store, redaction and masking, the log filter,
  the dispatcher's drain); the core's own tests run in
  the fork's `android-core.yml`, and again in CI's `rust` job when a change moves the submodule (TR-033). [code]
- **CI:** `docs`, `rust` (fmt, clippy, tests and the Android build of the bridge; skipped, with the libraries restored
  from a cache filled by `main` or by earlier runs of the same pull request, when the core's commit, `rust/`,
  `build-core.sh` and the `rust` job's own lines of `ci.yml` match a run that built them, TR-033, TR-037), `android`,
  `changes` (a pull request whose every file is under `docs/` or ends in `.md` skips `rust`, `android` and both
  emulator jobs, TR-041; a push to `main` runs everything) and
  `instrumented` (the device tests of the bridge, `core:data`, `core:media` and the service on an API 35 emulator in airplane mode, started only once
  `dumpsys connectivity` reports no active network three reads in a row, TR-035; for pull requests
  touching the core, the bridge, the service, `core:data`, `core:model`, `core:testing`, the app or the build, and
  every push to `main`; it fails on any `<failure`, `tests="0"` or missing result file, change 006); all five passed
  on PR 7. `core.yml` and
  `check-core.sh` are gone. [observed] In the fork, upstream's `ci` and `policy` and the fork's `android-core.yml` run on
  pull requests into `android-core`; the six publishing and housekeeping workflows are disabled. [code]
- **Release build (change 008):** `assembleRelease` makes an unsigned arm64-v8a APK shrunk by R8 (full mode, resource
  shrinking); the keep rules for JNA and the UniFFI bindings travel with `core:bridge` (`consumer-rules.pro`). Debug
  builds keep arm64-v8a and x86_64 only. The version comes from Gradle properties `zapfast.versionName` and
  `zapfast.versionCode` (set only by `release.yml` from the tag; otherwise `0.0.0-dev`, code 1); `BuildConfig.CORE_COMMIT`
  is the core submodule's commit. The adaptive launcher icon (cookie and bolt, with a themed layer) is in `app`.
  [code; tested: BuildConfigTest, LauncherIconScreenshotTest]
- **Release scripts:** `scripts/release.mjs` decides (version from a tag, the checks before a release, notes, size
  line, certificate comparison; `release.test.mjs`); `release-sign.sh` signs after the build (zipalign, apksigner v2
  and v3, arm64 only); `release-startup-check.sh` installs the signed arm64 APK on an offline emulator (ARM
  translation) and passes when the app draws, the core starts after it taps through Welcome's acknowledgment (change
  007), and nothing crashes; `make-single-use-key.sh` makes a key
  for one run. [code; observed: the start-up check on the local emulator, 2026-12-06]
- **CI `release-build`** (pull requests touching `android/`, `rust/`, `core/`, `scripts/` or the workflows, and every
  push to `main`): the release build signed with a single-use key, its `SHA256SUMS`, map, size line in the summary,
  the notes a release would have, a refused second key, and the start-up check. [code]
- **`release.yml`** (tag `v*`): `check` (tag, on `main`, CI passed for the commit, not released, higher, key ready),
  `build` in the `release` Environment (the owner's approval; reuses that CI run's core; signs; same certificate as the
  previous release; start-up check), `publish` (the only job that can write: a draft, files checked, checks repeated,
  published). The owner's steps: [docs/releasing.md](../releasing.md). [code; not yet run]

## Rules it enforces

- Releases come only from a `vMAJOR.MINOR.PATCH` tag on a commit of `main` whose CI passed, with a version higher than
  every published release, signed with the release key, which only `v*` tags in the `release` Environment can read and
  which is never an input of the Gradle build; from the second release on, with the previous release's certificate. A
  release is never visible without its APK and `SHA256SUMS`. [tested: release.test.mjs; code: release.yml]
- A release APK holds arm64-v8a libraries only, signed v2 and v3, and starts offline with the core running before it
  ships. [code: release-sign.sh, release-startup-check.sh; observed locally 2026-12-06]
- The application ID is `com.xenostar.zapfast` and must never change (PRD D-02): `ApplicationIdTest` in `app`
  compares the built app's `BuildConfig.APPLICATION_ID` with `Product.APPLICATION_ID`. [tested: ApplicationIdTest,
  ProductTest]
- No backup and no device transfer of anything (PRD F-SEC-1): `allowBackup=false`, and
  `data_extraction_rules.xml` excludes every domain, device-protected ones included. [code]
- The native build refuses any NDK other than 30.0.16248370 (TRD §9.1). [code]
- One core per process: a second `ZapCore.start` fails with "The core is already running in this process", and
  `RealCoreBridge.start` does nothing unless the state is `Stopped`. [code; observed: one start across rotation and
  reopening, change 004 AC-10]
- A missing or unreadable key never replaces the archive's key: `get` answers nothing, and the core then refuses to
  open the archive and writes nothing. [tested: LostKeyTest]
- The secret is never stored in plain form. [tested: KeystoreSecretStoreTest]
- The bridge's logs carry no number, pairing code or QR payload (PRD F-SEC-8). [tested: the redaction test in
  `tests.rs`; observed: logcat after the hands-on run, change 004 AC-9]
- The core's own lines (outside the protocol stack, whose lines become fixed summaries) have WhatsApp IDs replaced
  by `<jid>` and runs of 7 or more digits by `<number>` (`logging::scrubbed`, change 015). Before, debug builds wrote
  receipt lines with chat JIDs and numbers to logcat (seen on the OnePlus, 2026-12-12). [tested:
  `log_lines_lose_jids_and_numbers`]
- No test talks to WhatsApp: every instrumented test that starts the real core first fails if the device has an
  active network (`assertOffline` in `@Before`), so neither CI nor a phone attached by mistake reaches it. [tested:
  SmokeTest, LostKeyTest]
- The core-only build has no command or event that opens a file dialog, opens the log or updates the app: sending
  one does not compile (change 003, AC-5). [code]
- With no secret store installed, the core-only build does not open the archive and makes no key (spec 003,
  "Rules"). [tested: without_an_installed_store_no_archive_opens_and_no_key_is_made, in the fork]
- Feature modules depend only on `core:designsystem`, `core:model` and `core:data` (TRD §6.2); only `core:data`,
  `service`, `core:media` and the test module `core:testing` (its `FakeCoreBridge`) depend on `core:bridge`. [code]

- Only `core:designsystem` uses Material 3's experimental Expressive APIs (`MaterialShapes`, the loading
  indicators, `ExperimentalMaterial3ExpressiveApi`): `expressiveOptInCheck`, run by `detekt`, fails on any other
  Kotlin or Gradle file that names them (PRD R-7). [observed: a probe file in `feature:chats` failed the build]
- AMOLED changes only the surface roles of DESIGN §3.2 plus `surfaceDim`, and only when the result is dark.
  [tested: SchemesTest]
- No screenshot or Robolectric test starts the core: `robolectric.properties` in `core:testing` names a plain
  `Application`. [code]
- A changed screenshot fails `verifyRoborazziDebug` and names the file. [observed: a swapped image, change 005]
- One haptic per gesture (DESIGN §7). A component plays its own state change as its motion starts: a tick when a tap
  changes the tab, the option or, by the owner's typing, the mic↔send button; toggle on or off; a threshold once a
  gesture. A screen plays an outcome once. None plays on first show, rotation or restore. [tested: HapticsTest, NavBarTest,
  ButtonGroupTest, ComposerTest, ZapPullToRefreshTest, SeekBarTest, ButtonsTest, RoutesTest; observed: change 023's run]
- Every text colour stands out by at least 4.5 to 1 and every icon by 3 to 1, for any accent, at every contrast setting;
  disabled controls, the typing dots and a waveform's unplayed part are faint on purpose. Outgoing bubbles keep their
  standard colours at raised contrast, and floating surfaces get a 1 dp line. [tested: ReadableColoursTest, OutlineTest]
- Only `theme/VividScheme.kt` uses the colour library; its values are checked against Google's own tool. [tested:
  VividSchemeTest]
- Every animation uses one of three speeds (`ZapSpeed`), except the endless loops; under reduced motion each is instant and
  buttons keep their rest shape. [tested: SpeedsTest, ButtonsTest, ButtonGroupTest, ScreenTransitionsTest]
- The sample host and the sample chats are in debug builds only, and only adb can open the host. [tested: SampleHostTest;
  code: `release-build` in `ci.yml`]
- Gestures call the callbacks of the latest composition, and a cancelled swipe does not reply. [tested:
  BubbleTest.aSwipeUsesTheLatestCallbacks]

## Problems found

| # | Problem | Status |
|---|---|---|
| 1 | detekt 1.23.8 uses Gradle APIs removed in Gradle 10 and 11 and needs its own Kotlin 2.0.21 | Open, TR-022 |
| 2 | The debug APK is 159 MB: two unstripped core libraries, `libc++_shared.so` twice, and JNA's libraries for six ABIs (mips, armeabi among them) | Change 008: debug filtered to two ABIs (125 MB); the release APK is 45.2 MB, 0.2 MB over NFR-8's 45 MB (reported, not failed, owner 2026-12-06); item 30 owns the size |
| 3 | When the connection drops before linking (WhatsApp ends an unlinked session after its QR codes; the phone sleeps), the status stays "Not linked" and a pairing request fails at once with "Could not link by phone number" | Fixed in change 007 (TR-026): the fork clears the QR and code and starts a new pairing session; not yet seen on the phone |
| 4 | Shutdown, not used by the app yet: events the core queues while stopping are dropped; after a shutdown that returns false, `CoreBridge.state` keeps its last `Running` value; `shutdown` on the main thread while the sink waits in `runBlocking` to emit an error would deadlock (`core.rs`, `RealCoreBridge.kt`) | Fixed in change 006: the dispatcher reads `stopping` before it polls and the backend stays until it has drained, so queued events arrive; a missed deadline leaves `CoreState.Failed` and the service ends the process; `stop` runs on the lifecycle dispatcher, never the main thread |
| 5 | The core's cache root is `cacheDir/zapfast`, where the core keeps media, while TRD §12.1 wants media in `filesDir` | Open; the item that brings media decides |

## Questions

None open. Answered by the owner on 2026-11-29:

- DESIGN.md owns all visual values (TR-009); the WSL wrapper is path-independent (TR-010). [confirmed]
- v1.0 keeps D-08 in full; acceptance is on the OnePlus Nord CE 4 with a full pass on the Moto (TR-013). [confirmed]
- New P1 requirements added; F-ACT-3 and F-CON-1 are read from upstream at M0 (TR-015). [confirmed]
- Nothing goes upstream for now (TR-017); the TRD §3 module layout stays (TR-018); ShareActivity and IncomingCallActivity are allowed (TR-019); WSL always builds the native library, compileSdk is set by the scaffold (TR-020). [confirmed]

## How to test it

The commands in `CLAUDE.md` ("Commands"); hands-on, install the debug APK on the OnePlus as in
[testing.md](../testing.md); the instrumented tests run there offline through `scripts/phone-tests.ps1` (TR-032). Checklist: none yet (LW-006). Test data: none.

## Not yet checked

- Linking by QR (change 007 linked by pairing code on the OnePlus; its `build.md` lists the rest).
- The Moto Edge 40 Neo; a release build on a phone; the core after a device reboot or a Keystore reset.
- `release.yml` end to end (first run is the owner's `v0.1.0`); Obtainium installing and updating.
- Everything after the bridge minimum: the other commands and events, the data layer.
- The design system on a phone beyond the theme: the components are seen only in screenshots and JVM tests until the
  items that place them (haptics never felt; the composer on a real keyboard; the doodle's parallax in a real list;
  the fallback scheme on a ROM without dynamic colour; 200 % font on a device; TalkBack).
