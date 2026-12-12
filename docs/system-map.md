# System map

_2026-11-29. **Nothing is built yet.** This page is written from the product documents ([PRD](../PRD.md),
[TRD](../TRD.md), [DESIGN.md](design/DESIGN.md)) and the owner's answers during setup, and says what is
**planned**. Every "planned" line becomes a real one when the change that builds it is merged. Correct this file
when it is wrong; it is read before everything else._

## Profile

| | |
|---|---|
| What | ZapFast for Android: a personal, unofficial WhatsApp client that links to the owner's account as a companion (linked) device, with a Rust core (ZapFast) and a native Kotlin/Compose Material 3 Expressive UI ([PRD §1](../PRD.md#1-summary)) |
| Platforms | Android phones only, minSdk 31, compileSdk/targetSdk 37, application ID `com.xenostar.zapfast`, arm64-v8a release APKs (PRD D-02, D-03, D-15; TRD T-16, T-18) |
| People | One user: the owner, who is also the only developer ([PRD §4.1](../PRD.md#41-user)) |
| Money | None. Payments are out of scope ([PRD §7.3](../PRD.md#73-blocked-on-the-upstream-core-not-v1-tracked)) |
| Data | The owner's WhatsApp messages, contacts, media, call log and Signal keys, all on the device: SQLCipher archive keyed through Android Keystore, no backups, no telemetry ([TRD §12.1](../TRD.md#121-data-at-rest)). Export by chat export (F-EXP-*) and redacted diagnostics (F-SET-10); deletion by Unlink with wipe (F-SET-7) |
| Production | The owner's phones, installed from signed GitHub Releases through Obtainium (PRD D-13, §12): ZapFast runs on a second phone that also has the official app as a companion (PRD §4.2). Test and acceptance device: OnePlus Nord CE 4 (crDroid), always on USB debugging; Moto Edge 40 Neo for periodic full passes. The phones talk to WhatsApp's real servers |
| Team | The owner (XENOSTAR) does everything: product, engineering, review, release. Claude assists |

### This machine

Checked 2026-11-29 with the commands shown. Tools live on D: (C: has about 20 GB free; owner's rule).

- Windows 10 Home 10.0.19045. Git 2.51.2 (`git --version`), Node 24.21.0 (`node -v`). No GitHub CLI in this shell.
- **JDK:** 17.0.12 on PATH and `JAVA_HOME` (left as is for other projects); **JDK 21** (Temurin 21.0.13.1) at
  `D:\ProgramData\jdk-21.0.13.1+2`, for this project (TRD §6.1). The scaffold points Gradle at it.
- **Android SDK** at `D:\AppData\AndroidStudio\Sdk` (`ANDROID_HOME`): platforms `android-36`, `android-37.0`,
  `android-37.1`; build-tools 35.0.0, 36.0.0, 37.0.0; platform-tools 37.0.3 (`adb`); Windows NDKs 27.0 (its `package.xml` is corrupt; SDK tools warn) and 27.1.
  Command-line tools 23.0 are in `cmdline-tools\latest-2` (the old 22.0 in `latest` cannot read Google's current
  image index and could not be renamed while in use). Its `sdkmanager.bat` splits package names at `;`; use
  `cmdline-tools\latest-2\bin\android.exe --sdk=<sdk> sdk install "<package>"` instead.
- **No emulator** (removed 2026-12-07, TR-032): device tests run on the OnePlus by USB (`scripts/phone-tests.ps1`).
- **Limits** (TR-032): `%USERPROFILE%\.wslconfig` caps WSL at 6 GB and 4 cores; `~/.cargo/config.toml` in WSL caps
  cargo at 4 jobs; `android/gradle.properties` caps Gradle (3 GB heap, Kotlin daemon 2 GB, 4 workers).
- **Gradle cache:** `D:\AppData\Gradle` (`GRADLE_USER_HOME`).
- **WSL2:** distribution `Ubuntu-24.04`, disk at `D:\WSL\Ubuntu-24.04\ext4.vhdx`, default user root. Inside it:
  build-essential, clang 18, perl, make, git, python3; Rust 1.98.0 (rustup, with rustfmt, clippy and the
  `aarch64-linux-android` and `x86_64-linux-android` targets); `cargo-ndk` 4.1.2; Linux NDK r30
  (30.0.16248370) at `~/Android/Sdk/ndk/30.0.16248370`, `ANDROID_NDK_HOME` set in `~/.profile` (a login shell;
  CMake's Android support needs it, so non-login scripts export it). Checked by cross-compiling an empty `cdylib`
  for `arm64-v8a` (an ARM aarch64 `.so` came out). Added 2026-11-30 for the core (change 003): `cmake` (libopus),
  and for Linux builds of the core `libclang-dev`, `libasound2-dev`, `libpipewire-0.3-dev`. The fork is cloned at
  `~/src/zapfast-fork` (remote `upstream` = `crmne/zapfast`; its own git config uses Git for Windows' credential
  manager to push).
- Remote: `origin` = `https://github.com/Mrunal-Shah7/whatsapp-expressive.git` (private). No GitHub CLI, so pull requests
  are opened in the browser. CI: see "How it is tested".

### What only the owner can run

- Linking ZapFast to the real WhatsApp account (scanning a QR or typing a pairing code on the primary phone).
- Creating the GitHub repository and its secrets; pushing; tagging releases (`v*` tags start `release.yml`).
- The release keystore: generating it, storing it offline, putting it in CI secrets (TRD §11.3).
- Installing and updating through Obtainium on the phones; the 7-day soak; call tests between devices.
- Approving changes to the `Mrunal-Shah7/zapfast` core fork: pushes and merges into `android-core`, and its
  Actions settings (TRD §4.5).

## The parts

Planned in TRD §2, §3. The scaffold (item 1), the core fork (item 2), the bridge minimum (item 3) and the connection service (item 5, change 006) exist; the rest are to come.

| Part | Folder | What it does |
|---|---|---|
| Core (fork) | `core/zapfast/` (git submodule, `Mrunal-Shah7/zapfast` @ `android-core`, pinned to a commit) | Upstream ZapFast Rust core, built core-only (`--no-default-features --features core`): protocol, archive, worker, calls, voice, without the window, tray, dialogs or updater. The fork's own workflow (`android-core.yml`) checks that build on its pull requests; upstream's `ci.yml` checks the desktop build |
| FFI bridge | `rust/zapfast-ffi/`, `rust/uniffi-bindgen/` | UniFFI `ZapCore` (`start`, `send`, `shutdown`) over the core-only `Backend`; mirror `FfiCommand`/`FfiEvent` types with exhaustive `map.rs`; a `keyring-core` store that calls Kotlin's `SecretStore`; redacting Android logger. So far it carries `PairWithPhone`, `Reconnect` and `SetOnline`, the link status and errors (changes 004, 006, 015), the QR, code lifetimes, code refresh, sync progress and own number (change 007), and the listed chats, their updates and removals, and typing (change 015); its logger masks WhatsApp IDs and long numbers in the core's own lines (change 015). Planned: the rest of §5.3, audio/video pumps |
| App shell | `android/app/` | Application (starts nothing), single `MainActivity` (hosts onboarding's `OnboardingHost`; starts the connection service in `onStart` once acknowledged or linked, change 007), DI root (`AppModule` binds `ConnectionStarter`), manifest; once linked, the main shell (`shell/MainShell.kt`: Chats, Updates, Calls, Settings under the nav bar, Navigation 3) and `ShowOnline` (online while on screen), change 015. Planned: the conversation and the other destinations |
| Core modules | `android/core/{bridge,model,data,designsystem,media,notifications,security,testing}` | Built (change 004): `core:bridge` (generated bindings in `src/main/uniffi`, `.so` files in `jniLibs`, `RealCoreBridge`, the only owner of the core, and `KeystoreSecretStore`), `core:model` `CoreState`/`LinkStatus`, `core:data` `LinkRepository` (since change 007 also `AcknowledgmentStore`, `ConnectionStarter`, `NetworkMonitor` and `ConnectionStatus`, the last two moved from `service`). Built (change 005): `core:designsystem` (`ZapTheme` with wallpaper colours, fallback and AMOLED; Roboto Flex type; shapes and morphs; motion; haptics; 141 Material Symbols icons; the TRD §8.6 components; the design board, debug only) and `core:testing`'s screenshot helper. Planned: the other repositories; Media3/Coil; notifications; app lock; `FakeCoreBridge` fixtures in `core:testing` (`FakeCoreBridge` lives in `core:testing` (change 006)) |
| Features | `android/feature/{onboarding,chats,conversation,chatinfo,mediaviewer,updates,calls,settings,share,lock}` | One Compose feature module per area (`XxxRoute` + stateless `XxxScreen`). Built: `feature:onboarding` (change 007: Welcome, Permissions, Link with code and QR, Syncing; Navigation 3); `feature:chats` (change 015: the read-only chat list). The app module holds the main shell (`app/shell`: Chats and three placeholders under the nav bar) |
| Services | `android/service/` | Built (change 006): `ConnectionService` (`remoteMessaging` FGS, owns the core; linked always, unlinked only while on screen), `ConnectionController` (its logic), `BootReceiver` (boot and update, when linked), the watchdog, the `connection` and `errors` notifications. Planned: `CallService` |
| Benchmarks | `android/benchmark/` | Macrobenchmark and Baseline Profile generator |
| Build scripts | `scripts/build-core.sh`, `scripts/wsl-build-core.ps1`, `scripts/sync-upstream.sh` (planned) | Build the bridge and the core in WSL2 for both ABIs with `libc++_shared.so`, generate the Kotlin bindings from the host library, rebase the fork. (`scripts/check-docs.mjs` and `scripts/egm-root.mjs` are the cycle's) |
| CI | `.github/workflows/{ci,release}.yml` (`release` planned) | Docs, Rust (with the core's tests) and Android jobs (lint, unit and screenshot tests, the build); the bridge's and the service's instrumented tests on an offline emulator (path-filtered); signed release on tag |
| Design | [docs/design/](design/DESIGN.md) | Design tokens and per-screen specs, reference PNGs (dark and light), HTML renders, canvas source |

## The data

TRD §12.1, T-05, T-19. The archive, session store and key exist since change 004; the rest is planned:

- **Archive:** `filesDir/zapfast/state/accounts/<id>/archive.db` (the first account is `1`), SQLCipher, owned by the core. The only message store;
  Kotlin keeps no message database.
- **Session store:** `session.db` (Signal keys), same folder, app sandbox plus file-based encryption.
- **Media cache:** under `filesDir/zapfast/.../media`, size managed by the core. Today the core's cache root is
  `cacheDir/zapfast`, where the core would keep media; the item that brings media decides (TRD §12.1).
- **Archive key:** 32 random bytes wrapped by Keystore key `zapfast_archive_wrap`, at
  `noBackupFilesDir/keys/<service>-<user>.enc` (12-byte IV, then the ciphertext). Deleted with the app.
- **App preferences:** DataStore in `filesDir/datastore`; no secrets. So far one file, `connection.pb`: one byte, whether the account is linked (change 006).
- **Logs:** redacted ring buffer and crash files in `filesDir/logs/`.
- No server, no schema migrations of our own; the core owns its schema.

## Integrations

| Service | Used for | Real locally? | What it receives |
|---|---|---|---|
| WhatsApp servers (via the core) | Everything: linking, messages, media, calls | **Yes, always.** There is no WhatsApp test server. Only `FakeCoreBridge` avoids it | The owner's account traffic, end-to-end encrypted |
| Link-preview hosts | Link previews (core `FetchLinkPreview`) | Yes | HTTP requests to the linked site |
| GIF search provider (via core `SearchGifs`) | GIF search and trending | Yes | Search terms |
| OpenStreetMap tiles | Static map preview for locations | Yes | Tile coordinates, through the proxy (TRD §7.11, decided 2026-11-29) |
| GitHub (Releases, Actions) | CI and distribution | Yes | Source, signed APKs, CI secrets |
| Obtainium (on the phones) | Installing updates | Yes | A read-only GitHub token on the phone |

## How it runs locally

### Once

The toolchain is installed on this machine (see "This machine"). On another Windows machine: TRD §9.1, plus
`org.gradle.java.installations.paths=<JDK 21 folder>` in `GRADLE_USER_HOME/gradle.properties`, because
`android/gradle/gradle-daemon-jvm.properties` asks for a JDK 21 daemon.

### Each time

Copied from a terminal on 2026-12-01 (TR-025), Windows PowerShell:

```
.\scripts\wsl-build-core.ps1               # repository root: the core for arm64-v8a, and its Kotlin bindings
cd android
.\gradlew :app:assembleDebug                 # app/build/outputs/apk/debug/app-debug.apk
```

To run it: `adb install -r app\build\outputs\apk\debug\app-debug.apk` on the OnePlus with the SDK's `adb` (see
[testing.md](testing.md)). The app starts the real core, which talks to WhatsApp's servers, so it runs only within
the safety rules in `CLAUDE.md`. When more than one device is attached, name one (`$env:ANDROID_SERIAL`): Gradle and
`adb` otherwise use all of them or refuse. Afterwards: `.\gradlew --stop` and `wsl --terminate Ubuntu-24.04`.

### Local test data

None yet. Planned: `FakeCoreBridge` fixtures in `android/core/testing`, reusing the sample names and texts from the
design mocks so screenshot tests match the PNGs (DESIGN §12). Hands-on checks run on the owner's real account
(owner's choice, 2026-11-29), limited by the safety rules in `CLAUDE.md`.

## How it is tested

| Check | Command | State (2026-12-01) |
|---|---|---|
| Rust tests | `cargo test --locked` in `rust/` (WSL); the core's own: `cargo test --locked --no-default-features --features core` in `core/zapfast` | 12 passed; the core's pass in CI |
| Lint and format | `.\gradlew spotlessCheck detekt lint`; `cargo fmt --all --check`, `cargo clippy --all-targets -- -D warnings` | pass; lint warns only `GradleDependency` and `NewerVersionAvailable` |
| Unit tests | `.\gradlew test` | 115 tests, 0 failures (Robolectric for the design system's) |
| Screenshot tests | `.\gradlew verifyRoborazziDebug` (Roborazzi on Robolectric, any Compose module; helper in `core:testing`) | 84 images; CI's `android` job verifies them (change 005) |
| Instrumented tests | `.\scripts\phone-tests.ps1` (the OnePlus by USB, taken offline and put back; it checks the result files); CI runs them on an x86_64 emulator | 10 tests, 0 failures (smoke, Keystore, lost key, stop; notifications, network monitor) |
| Benchmarks | Macrobenchmark on a physical device | module exists, no benchmarks (item 30) |
| CI | `.github/workflows/ci.yml`: docs, rust (with the core's tests), android jobs on every pull request and push to `main`; `instrumented` on an offline emulator for pull requests touching the core, the bridge, the service, `core:data`, `core:model`, `core:testing`, the app or the build, and every push to `main` (TRD §11.1); it fails on any `<failure`, `tests="0"` or missing result file | green; `instrumented` from change 004, the service's tests from change 006 |
| Hands-on | By checklist, see [testing.md](testing.md) | the link screen on the OnePlus (change 004); no checklist yet |

## How it deploys

Built in change 008, not yet run: pushing a `v*` tag runs `.github/workflows/release.yml`. It refuses a tag that is
not on `main`, whose commit has no passing CI run, that is not higher than every release, or while the key is not set
up; then, after the owner's approval in the `release` Environment, builds the arm64 APK with R8 using that CI run's
core, signs it with `apksigner` (v2, v3), starts it on an offline emulator, and publishes it with `SHA256SUMS` and the
R8 map as a GitHub release (a pre-release for `v0.*`). Obtainium on the Moto picks up `arm64-v8a.apk`. Only the owner
tags, makes the key and sets the secrets: [releasing.md](releasing.md). Checked from outside by Obtainium offering
the update and the release page's checksum.

**Rollback:** none planned in the TRD. Android does not allow installing a lower `versionCode` over a higher one
without uninstalling, and uninstalling loses the archive and the link. Rollback is "tag a fix forward". Never
practised.

## Risk areas

- **The real account.** Every hands-on check talks to WhatsApp for real; a bad send, unlink or wipe is not
  undoable. Unofficial clients risk suspension (PRD R-1).
- **The archive key.** Losing or invalidating the Keystore key makes the archive unreadable (TRD §12.2).
- **The release keystore.** Losing it means uninstall, relink and lose the archive (TRD §11.3).
- **Upstream protocol changes** break the core (PRD R-2); the fork rebase is monthly (TRD §4.5).
- **Background kills** by the ROM stop delivery silently (PRD R-3).
- **Logs** must never contain message contents, numbers, keys or pairing payloads (F-SEC-8).

## What is missing

Everything the cycle assumes, since there is no code. Each item is a "Later work" line in the
[index](README.md#later-work-agreed-not-scheduled):

- Branch protection on `main` and CI secrets for the remote `Mrunal-Shah7/whatsapp-expressive` (TRD §3).
- A release keystore and a rollback story.
- A smoke checklist and any run log (left for the first change with screens).

## Questions

None open. The checkout path (TR-010) was answered on 2026-11-29: the WSL wrapper works from any folder (TRD §9.1).
