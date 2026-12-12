# Build note: first run, linking and the initial sync (TR-030)

Branch `feature/onboarding`, from `main` (`97236ec`). Built 2026-12-06 to 2026-12-08. The core change is fork pull
request Mrunal-Shah7/zapfast#4 (`fix/android-onboarding-link`, commit `7fe7049`, merged as `28b0c8e`). Merged as
[PR 18](https://github.com/Mrunal-Shah7/whatsapp-expressive/pull/18) (merge `d7b56a7`, 2026-12-11), CI 6 of 6 green on
`704effe`.

## Problem

ZapFast had no first run: change 004's test screen linked nothing, and the service could reach WhatsApp before the
owner had accepted the risk. [spec.md](spec.md).

## Cause

Build-order item 6 was not built: no Welcome, Permissions, Link (code and QR), Syncing or Home; no risk
acknowledgment; the core gave the app no QR, sync progress, own number, code or QR lifetimes, and a pre-link session
that WhatsApp had dropped stayed dead (TR-026, review 10 Problems #3).

## Change

- **Core (fork, PR 4):** `worker.rs` restarts the pairing session when the connection drops before linking while a QR
  or code shows (once while one is pending); new events `PairingLifetimes` and `PairCodeRefresh`; the device is named
  "ZapFast (Android)" on Android; `app.rs` ignores the two events. One commit (plan, "Decided while building").
- **Bridge (`rust/zapfast-ffi`):** passes the QR, the code with its lifetime, the refresh, sync progress and the own
  number; `Debug` redacts them. 16 tests.
- **`core:model`, `core:bridge`:** `PairingQr`, `PairingCode`, `CodeRefresh`, `SyncState` (redacting `toString`);
  `RealCoreBridge` attaches lifetimes and the refresh to the `Unlinked` that follows them.
- **`core:data`:** `LinkRepository` (sync, own number, usable network), `DataStoreAcknowledgmentStore`
  (`onboarding.pb`), `ConnectionStarter`; `NetworkMonitor` and `ConnectionStatus` moved here from `service`.
- **`core:designsystem`:** icons `wifi_off` and `error` (141); `ZapStatusIndicator` and `ZapGrantBadge` with their
  morphs; `ZapWavyProgress` and `ZapConnectedToggle` wrappers.
- **`feature:onboarding` (new):** Welcome, Permissions, Link (code and QR tabs, renewal, brightness, copy), Syncing and a
  placeholder Home, on Navigation 3, with their view models; 24 screenshots.
- **`app`:** `MainActivity` hosts onboarding and starts the service only when acknowledged or linked
  (`shouldStartService`); change 004's link screen and its tests are gone.
- **`service`:** uses the moved monitor and words; its titles moved to `core:data`.
- **`scripts/phone-tests.ps1`:** the offline check ran under `$ErrorActionPreference = 'Stop'`, so ping's "Network is
  unreachable" on stderr ended the script the moment the phone went offline (first phone run, TR-032). It now runs
  under 'Continue'.
- **Docs:** system reviews 01, 08 and 10; the system map; CLAUDE.md's commands; plan "Decided while building".

## How it was checked

- **Commands** (2026-12-07 and 2026-12-08, Windows; Rust in WSL):
  - `.\gradlew test`: 201 tests in 45 classes, 0 failures. New: `PureRulesTest.kt` (keys, permissions, display number,
    QR matrix), `PhoneNumberTest`, `LinkStatusLineTest`, `CodeRenewalTest`, `LinkViewModelTest` (19),
    `ViewModelsTest.kt` (Welcome, Onboarding, Syncing, Home), `RoutesTest` (copy, brightness, resume, restoration),
    `OnboardingScreenshotTest`, `StatusMorphTest`, `AcknowledgmentStoreTest`, `ConnectionStatusTest`,
    `FlagSerializerTest`, `StartPolicyTest`.
  - `.\gradlew spotlessCheck detekt lint`: `BUILD SUCCESSFUL`. Lint's warnings: `MissingApplicationIcon`, and
    "newer version available" notices for the catalog (Compose BOM 2026.12.00, Navigation 3 1.2.2, Kotlin 2.5.0, Hilt
    2.61, Roborazzi 1.81.0, ZXing 3.5.4), not acted on here.
  - `.\gradlew verifyRoborazziDebug`: 110 images (86 `core:designsystem`, 24 `feature:onboarding`); none of the 86
    earlier images changed.
  - `.\gradlew :app:assembleDebug`: `BUILD SUCCESSFUL`.
  - Bridge: `cargo fmt --all --check`, `cargo clippy --locked --all-targets -- -D warnings`, `cargo test --locked`
    (16 passed). Fork: `cargo fmt --all --check`; `cargo test --locked --no-default-features --features core --
    backend::worker` (588 passed); core-only clippy clean. The fork's default-feature clippy and full tests are its CI's.
  - `.\scripts\phone-tests.ps1` on the OnePlus: `PASSED: 10 tests, 0 failures.`, network put back.
  - `node scripts/check-docs.mjs`: `docs: no findings`.
- **Screens against the design:** each image compared with `docs/design/screens/` in dark and light. Close; changed
  after the comparison: the QR chips (filled pills), the QR badge (`primary`), the QR instructions (`bodyMedium`).
  Left: numbers show as plain digits where the mocks group them (review 01 Problems #2); Syncing shows no chat and
  message counts (spec). The owner approved the 24 images against `docs/design/screens/` (AC-17; owner, 2026-12-08, "Item 6: Approved").
- **Hands-on** (debug build `0679cf4`, OnePlus Nord CE 4 by USB, no SIM, Wi-Fi; the owner's main account, 2026-12-08;
  the owner typed the number and entered the code):

  | AC | Seen |
  |---|---|
  | AC-22 | Installed over the change 004/006 build: Welcome, in the wallpaper colours; no service, no ZapFast log line |
  | AC-1, AC-2 | Nothing ran before the tick; "Get started" started the service once, the core reported "unlinked" |
  | AC-4, AC-5 | Notifications showed "Allowed" (granted under the earlier build); battery "Not now" showed "Not allowed. Messages may arrive late" |
  | AC-10, AC-11 | QR tab: the code with "Refreshes in 0:44", window brightness 1.0; back on the code tab the override was gone |
  | AC-12 | Airplane mode on Link: "Waiting for network"; on return "reconnect: network appeared", a new pairing session, "Waiting for your phone…" |
  | AC-16 | Back to Permissions and Welcome, forward again: the tick was kept; the battery card offered "Not now" again (plan, "left as is") |
  | AC-23, AC-20 | Linked by pairing code: "You're linked", the number, "ZapFast (Android)"; both flags stored |
  | AC-14 | Indeterminate bar, then "Recent chats synced" 100% |
  | AC-15 | "Open chats": Home, "No chats yet" |
  | AC-24 | No exemption, process ended with `run-as … kill -9`: new process, "service: started (restart)", one "core started", "Connected", no "could not resolve". The screen read awake at the end, so it may not have stayed off |
  | AC-25 | Battery set to Unrestricted in Android's settings (listed as exempt); tapping "Connected" opened ZapFast |
  | AC-27 | No SIM, so only Wi-Fi: off gave "network: not usable" and a disconnect; on gave one reconnect and "Connected" in 4 s |
  | AC-28 | Airplane mode while linked: one reconnect, "Connected" in 19 s |
  | AC-29 | Restart: unlocked 21:27:12; first ZapFast line 21:27:27 ("boot: starting the service (boot)"); "Connected" 21:27:29 |
  | AC-30 | Installed over itself: "boot: starting the service (update)", "Connected" in 3 s |
  | AC-26 | ZapFast in the background, screen off 21:27 to 21:57 (never seen awake): the same process throughout, no service stop, no reconnect, no "asleep" line, no link change |
  | AC-31 | Marker `zapcheck-velvet-42` sent in the owner's "Message yourself" chat. All log buffers searched in memory: in ZapFast's lines, 0 for the marker, 10+ digit runs, JIDs, code shapes, QR payloads, SSIDs; the marker appeared once, in `adbd`'s record of the `input text` command. One IPv4 address: see "Found while building" |

- **The way back:** Back from each screen; tab switches; airplane mode before and after linking. Unlink is item 28's.
- **Awkward data:** in tests only: 7, 8, 15 and 16 digits, a leading 0, "Other code…" with 4 digits, a changed number
  while a code shows, a code from before the screen, a late shorter lifetime.
- **Run log:** none kept: the logcat recording was searched and deleted; one screenshot that showed the number was
  deleted.
- Test data created was removed: the marker message stays in the owner's own chat (the owner may delete it).

## Found while building

- The view-model tests never ended: the countdown ticks while a code or QR shows and `runTest` drains every timer.
  Fixed in the tests (plan).
- After the review: a code kept renewing for a number the owner had since changed, and a code from before the screen
  could stick at 0:00; Syncing could end a running sync after 20 quiet seconds. Fixed, with tests (plan).
- `phone-tests.ps1` stopped at its own offline check on the first phone run. Fixed here.
- A Debug line from the core logs WhatsApp's server address ("connected to <address>:443"). It is WhatsApp's server,
  not the owner's address, but spec 006 AC-19 says no IP address from the app. Not fixed here; for the owner to decide
  (it comes from the core's own diagnostics).
- GitHub had switched Actions off on the fork ("due to the scale of GitHub Actions usage"), so fork PR 4 ran no CI
  until the owner switched them on (2026-12-08).
- The fork's "Dependency advisories" job then failed on three `serde_json` 1.0.154 advisories published 2026-12-06
  (RUSTSEC-2026-0649, -0650, -0659); the bridge's `rust/Cargo.lock` had the same version. Both now lock 1.0.157
  (fork commit `eee5ed7` on PR 4, merged as `28b0c8e`, where `core/zapfast` now points; `rust/Cargo.lock` here). `cargo audit`: no vulnerabilities (allowed warnings
  only); bridge tests 16 passed, clippy clean.
- Merging `main` (change 008, release pipeline): its start-up check waited for the core right after opening the app,
  which AC-1 now forbids before the acknowledgment. It now taps through Welcome first (plan). After the merge: `test` 204 tests in 47 classes, 0 failures; `verifyRoborazziDebug` 112 images (`app` has 2, not the 4 main's CLAUDE.md said); `spotlessCheck detekt lint` clean.
- CI's `release-build` (run 48337790221, both attempts): "I understand the risk" was not on the screen. Welcome is
  taller than CI's emulator screen and uiautomator sees only what is visible, so the check now scrolls down between
  reads and names the texts it saw when it fails. The `instrumented` failures in the same run are the offline-wait
  flake that TR-035 (PR 23) fixes.

## Not checked

- AC-27's switch from Wi-Fi to mobile data: the OnePlus has no SIM.
- AC-24 with the screen certainly off for the whole run.
- Linking by QR (the scanner reading the QR, AC-23's last part): the code was used.
- A refusal of notifications "for good": it would need a settings reset on the owner's phone; unit tests only.
- The copy's behaviour below API 33; the Moto; a release build.

## Way back

Revert the merge. `onboarding.pb` is then unused and harmless; the linked session and `connection.pb` stay, so the
reverted build (change 006's) opens linked. The fork change stays on `android-core` unless reverted there too; the
desktop app ignores the two new events.
