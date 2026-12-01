# Plan: the app starts the core and shows its link status

**Status:** Built (agreed: engineer, 2026-11-30; built 2026-12-01)
**Triage:** [TR-025](../../triage.md) · **Spec:** [spec.md](spec.md) · **Branch:** `feature/ffi-bridge` from `main`
**EGM review:** plan 2026-11-30: 2 blocker, 16 major, 14 nit; 32 fixed, 0 contested, 0 escalated, 0 declined

<!-- Status becomes: Agreed (engineer, YYYY-MM-DD) | Building | Built | Merged (PR n) | Dropped: reason.
     EGM review becomes the result line written by the egm-gate skill, or: skipped (role, YYYY-MM-DD): reason.
     It must be one of those two before the status is Agreed.
     No file changes before Agreed. Ready when someone else could build from this alone, without making a choice. -->

## Detailed Implementation Plan

Facts this plan rests on, read on 2026-11-30 in the core at `a554246` and in this repository (beyond the spec's
"What was found"):

- The core patches the egui crates and winit from crmne's forks and sets `[profile.dev] debug = "line-tables-only"`
  and `[profile.dev.package."*"] opt-level = 2`. Cargo applies patches and profiles only from the workspace root,
  so `rust/Cargo.toml` repeats them. Patches unused in the core-only graph (eframe, egui-winit, winit) give
  "patch not used" warnings, accepted.
- Paths: `zapfast::backend::{Backend, Command, Event, LinkStatus, Waker}` (the core-only `Waker::new(closure)`,
  `wake()`), `zapfast::paths::{AppDirs, AccountDirs}` (`AppDirs` has public `config`, `state`, `cache`, `runtime`;
  `AppDirs::account(&id)` gives `<state>/accounts/<id>` and `<cache>/accounts/<id>`), `zapfast::model::AccountId`
  (`first()` is `"1"`), `zapfast::diagnostics::{is_protocol_target, protocol_summary}`.
- `Event` has 93 variants, 88 in the core-only build (the 5 `Update*` are desktop-only). `Command` is matched the
  same way (core-only variants only).
- Upstream's desktop log setup (`main.rs`): `redact_protocol` redacts when the record's target or module path is a
  protocol target; the filter is `warn,zapfast=info,fastframe_fonts=info,Client=info,arboard=error`, verbose
  `info,zapfast=debug,whatsapp_rust=debug,wacore=debug`. TRD §12.4 calls this `fastframe_log::redact`.
- `keyring-core` 1.0.1: a store implements `CredentialStoreApi` (`vendor`, `id`, `build(service, user, mods)`,
  `as_any`); a credential implements `CredentialApi` (`set_secret`, `get_secret`, `delete_credential`,
  `get_credential`, `get_specifiers`, `as_any`); "nothing stored" is `Error::NoEntry`;
  `keyring_core::set_default_store(Arc<CredentialStore>)` installs a store for the process.
- rustls: `ureq` (WhatsApp) brings its own `ring` provider; `reqwest` gets one from the core's `https_ready()`. The
  bridge installs nothing.
- Versions on 2026-11-30: UniFFI 0.33.0, `android_logger` 0.15.1, JNA 5.19.1, kotlinx-coroutines 1.11.0, AndroidX
  Test runner 1.7.0 and ext-junit 1.3.0, `hilt-lifecycle-viewmodel-compose` 1.4.0; Kotlin 2.4.21 and lifecycle
  2.11.1 from `android/gradle/libs.versions.toml`.
- In this repository: `.gitignore` ignores `android/core/bridge/src/main/jniLibs/` and `.../uniffi/`; `core:data`
  depends on `core:bridge`; `buildRustCore` is not wired to `preBuild`; no manifest declares `INTERNET`; detekt reads
  only `src/{main,test,androidTest}/kotlin`; no convention plugin sets `testInstrumentationRunner`.

### Files that change

Kotlin paths below are under `src/main/kotlin/com/xenostar/zapfast/` of the module unless given in full.

**Rust** (`rust/`):

| File | Change |
|---|---|
| `rust/Cargo.toml` | edited. `members = ["zapfast-ffi", "uniffi-bindgen"]`; `[patch.crates-io]` and `[profile.dev]`/`[profile.dev.package."*"]` copied from `core/zapfast/Cargo.toml`, with a comment that they must match the core's. |
| `rust/Cargo.lock` | replaced. Seeded from `core/zapfast/Cargo.lock`, then resolved by the first build: every crate both use keeps the core's version; step 1 lists any difference, and a difference stops the step for the owner's decision. |
| `rust/zapfast-ffi/Cargo.toml` | edited. `zapfast = { path = "../../core/zapfast", default-features = false, features = ["core"] }`, `uniffi = "0.33"`, `log = "0.4"`, `keyring-core = "1"`, `thiserror = "2"`; `[target.'cfg(target_os = "android")'.dependencies] android_logger = "0.15"`. `crate-type = ["cdylib", "lib"]` unchanged. |
| `rust/zapfast-ffi/src/lib.rs` | rewritten. `uniffi::setup_scaffolding!();`, `mod api; mod core; mod logging; mod map; mod store;`, `#[cfg(test)] mod tests;`, `bridge_version()` kept. |
| `rust/zapfast-ffi/src/api.rs` | new. `CoreConfig { files_dir: String, cache_dir: String, log_level: LogLevel }` (no `device_name`, spec Concerns); `LogLevel { Error, Warn, Info, Debug }`; callback interfaces `EventSink { fn on_event(&self, event: FfiEvent) }` and `SecretStore { fn get(&self, service: String, user: String) -> Option<Vec<u8>>; fn set(&self, service: String, user: String, secret: Vec<u8>) -> Result<(), FfiError>; fn delete(&self, service: String, user: String) -> Result<(), FfiError> }`; object `ZapCore` (constructor `start(config, sink: Box<dyn EventSink>, secrets: Box<dyn SecretStore>) -> Result<Arc<ZapCore>, FfiError>`, `send(&self, command: FfiCommand)`, `shutdown(&self, deadline_ms: u32) -> bool`); `FfiCommand { PairWithPhone { number: String } }`; `FfiEvent { Link { status: FfiLinkStatus }, Error { message: String } }`; `FfiLinkStatus { Starting, Unlinked { pair_code: Option<String> }, Connecting, Connected, Disconnected { reason: String }, LoggedOut, Failed { reason: String } }`; `FfiError` (`thiserror`, `uniffi::Error`): `Io`, `Crypto`, `NotLinked`, `Protocol`, `Timeout`, `Invalid`, `Internal`, each `{ reason: String }`; `impl From<uniffi::UnexpectedUniFFICallbackError> for FfiError` → `Internal { reason: <its reason> }`. |
| `rust/zapfast-ffi/src/core.rs` | new. A process-wide `RUNNING: AtomicBool`. `start`: initialise logging once (`OnceLock`); if `RUNNING` is set, `Err(Invalid { reason: "The core is already running in this process" })`; set it; create the folders; install the key store (`set_default_store`); `let dirs = AppDirs { config: <files>/config, state: <files>/state, cache: <cache>, runtime: <files>/run }.account(&AccountId::first())`; `Backend::spawn(dirs, Waker::new(move || { let _ = wake_tx.send(()); }))`; `backend.take_startup()` and `send(())`; log "core started" at Info; start the dispatcher thread `zapfast-ffi-events`. Any error before `spawn` clears `RUNNING`. `spawn` panics only if threads cannot be created (abort, accepted). The backend sits in `Mutex<Option<Backend>>`. **Dispatcher:** waits on the wake channel; locks, collects `backend.poll()` into a `Vec`, unlocks; maps each event and calls `sink.on_event` with no lock held; exits when `stopping` is set after its last drain. **`send`:** maps the command; locks; `backend.send`; unlocks. **`shutdown(ms)`:** if a previous shutdown returned false, return false; lock; `request_shutdown`; `wait_for_shutdown(now + ms)`; unlock; set `stopping`; wake the dispatcher through a sender `ZapCore` keeps; join it. True: clear `RUNNING`. False: keep `RUNNING` (a new start refuses until the process restarts) and remember the result. |
| `rust/zapfast-ffi/src/store.rs` | new. `BridgeStore` (`CredentialStoreApi`, vendor `zapfast-android`, id `secret-store`, `build` returns an `Entry` of `BridgeCredential { service, user, store }`) and `BridgeCredential` (`CredentialApi`): `get_secret`: the app's `Some(bytes)` → `Ok(bytes)`, `None` → `Err(Error::NoEntry)`; `set_secret`/`delete_credential` → `Ok`, or `Err(Error::PlatformFailure(<the message, boxed>))`; `get_credential` → itself; `get_specifiers` → `(service, user)`. |
| `rust/zapfast-ffi/src/map.rs` | new, `#![deny(clippy::wildcard_enum_match_arm)]`. `command(FfiCommand) -> Command` (`PairWithPhone { number }` → `Command::PairWithPhone(number)`); `fn exposed(command: &Command) -> bool`, an exhaustive `match` with `PairWithPhone(_) => true` and every other core-only `Command` variant in one arm returning `false` (patterns `X`, `X(..)`, `X { .. }`), so a new core command stops the build; `event(Event) -> Option<FfiEvent>`: `Link(status)` → `Link` (`Unlinked` keeps only `pair_code`), `Error(message)` → `Error`, and the other 86 core-only variants in one arm returning `None`. |
| `rust/zapfast-ffi/src/logging.rs` | new. Android only: `android_logger::init_once(Config::default().with_tag("zapfast").with_max_level(LevelFilter::Trace).with_filter(<filter>).format(<redacting formatter>))`. Filter: release (`LogLevel::Info`) `warn,zapfast=info,zapfast_ffi=info,Client=info`; debug (`LogLevel::Debug`) `info,zapfast=debug,zapfast_ffi=debug,whatsapp_rust=debug,wacore=debug`. Formatter: when `is_protocol_target(record.target())` or `is_protocol_target(record.module_path().unwrap_or_default())`, write `protocol_summary(message)`; otherwise the message. |
| `rust/zapfast-ffi/src/tests.rs` | new. Mapping: `PairWithPhone`; `exposed` true only for it; every `LinkStatus` variant; `Unlinked` drops `qr` and `pairing_phone`; `Error`; three unmapped events give `None`. Store: `NoEntry`, bytes, set and delete passed through and failing, with a fake `SecretStore`. Redaction: a protocol target and a protocol module path are summarised, another target is not. |
| `rust/uniffi-bindgen/Cargo.toml`, `src/main.rs` | new. `uniffi = { version = "0.33", features = ["cli"] }`; `fn main() { uniffi::uniffi_bindgen_main() }`. |

**Scripts and CI:**

| File | Change |
|---|---|
| `scripts/build-core.sh` | edited. `cargo ndk` gains `--link-libcxx-shared` (Decided while building). After `cargo ndk`: `cargo build -p zapfast-ffi` (host, debug: unstripped, with UniFFI's metadata; our release profile strips it); clear `android/core/bridge/src/main/uniffi`; `cargo run -p uniffi-bindgen -- generate --library "$CARGO_TARGET_DIR/debug/libzapfast_ffi.so" --language kotlin --out-dir android/core/bridge/src/main/uniffi`; print the generated file under `Built:`. |
| `scripts/check-core.sh` | deleted (the core builds inside `build-core.sh`). |
| `scripts/wsl-build-core.ps1` | edited. The `-CheckCore` switch and its help line removed. |
| `.github/workflows/core.yml` | deleted (spec). |
| `.github/workflows/ci.yml` | edited. **`rust`:** `actions/checkout@v4` with `submodules: true`; `sudo apt-get install -y libasound2-dev libpipewire-0.3-dev clang libclang-dev cmake`; after `cargo test`, `cargo test --locked --no-default-features --features core` with `working-directory: core/zapfast`; `core-artifacts` uploads `android/core/bridge/src/main/jniLibs` and `android/core/bridge/src/main/uniffi`. **`android`:** downloads `core-artifacts` to `android/core/bridge/src/main`. **`changes`** (new): `actions/checkout@v4` with `fetch-depth: 0`; on `pull_request`, the command under this table sets output `run` to `true` or `false`; on `push` (only `main` triggers it) `true`. **`instrumented`** (new): `needs: [rust, changes]`, `if: needs.changes.outputs.run == 'true'`, `timeout-minutes: 45`; KVM udev rule step; `core-artifacts` downloaded to `android/core/bridge/src/main`; JDK 21; Gradle setup; `reactivecircus/android-emulator-runner@v2` with `api-level: 35`, `arch: x86_64`, `target: google_apis`, `emulator-options: -no-snapshot -no-window -noaudio -no-boot-anim -gpu swiftshader_indirect`, `working-directory: android`, `script: adb shell cmd connectivity airplane-mode enable && ./gradlew :core:bridge:connectedDebugAndroidTest`. |

The `changes` job's test, in bash:

```bash
if git diff --name-only "${{ github.event.pull_request.base.sha }}"...HEAD \
  | grep -qE '^(rust/|core/|scripts/|\.gitmodules|\.github/workflows/|android/gradle/|android/build-logic/|android/core/bridge/|android/app/)'
then echo "run=true" >> "$GITHUB_OUTPUT"; else echo "run=false" >> "$GITHUB_OUTPUT"; fi
```

**Android** (`android/`):

| File | Change |
|---|---|
| `gradle/libs.versions.toml` | edited. Versions `jna = "5.19.1"`, `coroutines = "1.11.0"`, `androidxTestRunner = "1.7.0"`, `androidxTestExtJunit = "1.3.0"`, `hiltLifecycleViewmodelCompose = "1.4.0"`. Libraries `jna` (`net.java.dev.jna:jna`), `kotlinx-coroutines-android`, `kotlinx-coroutines-test` (`org.jetbrains.kotlinx:…`, `coroutines`), `androidx-test-runner` (`androidx.test:runner`), `androidx-test-ext-junit` (`androidx.test.ext:junit`), `androidx-hilt-lifecycle-viewmodel-compose` (`androidx.hilt:hilt-lifecycle-viewmodel-compose`), `androidx-lifecycle-viewmodel-compose` and `androidx-lifecycle-runtime-compose` (`androidx.lifecycle:…`, `version.ref = "lifecycle"`). |
| `build-logic/convention/src/main/kotlin/ZapFastAndroid.kt` | edited. `defaultConfig.testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"`. |
| `build-logic/convention/src/main/kotlin/RustConventionPlugin.kt` | edited. Registers `checkCoreBuilt`, and `preBuild` depends on it: it fails with "The core is not built. Run .\\scripts\\wsl-build-core.ps1 -WithX86 (WSL) first." when `src/main/uniffi` or `src/main/jniLibs` holds no file. `buildRustCore` stays manual (Rejected alternatives); the comment updated. |
| `build.gradle.kts` (root) | edited. Spotless's Kotlin `targetExclude` adds `**/src/main/uniffi/**` (detekt already reads only `src/*/kotlin`). |
| `core/model/src/main/kotlin/com/xenostar/zapfast/core/model/CoreState.kt` | new. `sealed interface CoreState { data object Stopped; data object Starting; data class Running(val link: LinkStatus); data class Failed(val reason: String) }`; `sealed interface LinkStatus { data object Starting; data class Unlinked(val pairCode: String?); data object Connecting; data object Connected; data class Disconnected(val reason: String); data object LoggedOut; data class Failed(val reason: String) }`. |
| `core/bridge/src/main/AndroidManifest.xml` | new. `INTERNET` and `ACCESS_NETWORK_STATE` (merged into the app and the bridge's test APK). |
| `core/bridge/build.gradle.kts` | edited. Plugin `zapfast.android.hilt`; `android { sourceSets { getByName("main") { kotlin.directories.add("src/main/uniffi") } } }`; `implementation(libs.jna) { artifact { type = "aar" } }`, `implementation(project(":core:model"))`, `implementation(libs.kotlinx.coroutines.android)`; `androidTestImplementation` runner and ext-junit. |
| `core/bridge/.../core/bridge/CoreBridge.kt` | new. `interface CoreBridge { val state: StateFlow<CoreState>; val errors: SharedFlow<String>; fun start(); fun send(command: FfiCommand); fun shutdown(deadlineMs: UInt): Boolean }`. |
| `core/bridge/.../core/bridge/RealCoreBridge.kt` | new. `@Singleton class RealCoreBridge @Inject constructor(@ApplicationContext context: Context, @ApplicationScope scope: CoroutineScope)`. `state` (a `MutableStateFlow`, `Stopped`): `start()` returns if not `Stopped`, sets `Starting`, then on `scope.launch(Dispatchers.IO)` calls `ZapCore.start(CoreConfig(<filesDir>/zapfast, <cacheDir>/zapfast, Debug if `ApplicationInfo.FLAG_DEBUGGABLE` else Info), sink, KeystoreSecretStore(File(noBackupFilesDir, "keys"), "zapfast_archive_wrap"))`; on any `Throwable` (a library that does not load included) `state = Failed("Could not start the core: <message>")`. The sink maps `FfiEvent.Link` to `state = Running(<mapped LinkStatus>)` and `FfiEvent.Error` to `errors.emit` (a `MutableSharedFlow` with no replay: no drop while a collector is subscribed); a Kotlin exception in the sink is logged, never rethrown. `send` when the core is not running emits "The core is not running" to `errors`. |
| `core/bridge/.../core/bridge/KeystoreSecretStore.kt` | new. `class KeystoreSecretStore(keysDir: File, keyAlias: String) : SecretStore`. Keystore key: AndroidKeyStore, AES, GCM, NoPadding, 256 bits, `setUserAuthenticationRequired(false)`, `setUnlockedDeviceRequired(false)`; created only by `set`. File `keysDir/<service>-<user>.enc` (characters outside `[A-Za-z0-9._-]` → `_`), content 12-byte IV + ciphertext, written to a temporary file and renamed. Every method catches every `Throwable`: `get` → `null` (missing file, no key, or any failure; failures logged as "A stored secret could not be read", no names, no bytes); `set`/`delete` → `throw FfiException.Io(<message>)`. |
| `core/bridge/.../core/bridge/BridgeModule.kt` | new. `@Qualifier annotation class ApplicationScope`; provides `@ApplicationScope CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)`; binds `CoreBridge` to `RealCoreBridge`. |
| `core/bridge/src/androidTest/kotlin/com/xenostar/zapfast/core/bridge/` | new. `TempFileSecretStore.kt`, `RecordingSecretStore.kt` (test doubles); `SmokeTest.kt`, `KeystoreSecretStoreTest.kt`, `LostKeyTest.kt` (see Proof). |
| `core/data/build.gradle.kts` | edited. `zapfast.android.hilt`; `kotlinx-coroutines-android`; `testImplementation(libs.junit4)`, `testImplementation(libs.kotlinx.coroutines.test)`. |
| `core/data/.../core/data/LinkRepository.kt` | new. `interface LinkRepository { val state: StateFlow<CoreState>; val errors: SharedFlow<String>; fun start(); fun requestPairingCode(digits: String) }`; `@Singleton class DefaultLinkRepository @Inject constructor(bridge: CoreBridge)`: `state` and `errors` are the bridge's; `start()` → `bridge.start()`; `requestPairingCode` → `bridge.send(FfiCommand.PairWithPhone(digits))`. |
| `core/data/.../core/data/DataModule.kt` | new. Binds `LinkRepository` to `DefaultLinkRepository`. |
| `core/data/src/test/kotlin/com/xenostar/zapfast/core/data/` | new. `FakeCoreBridge.kt` (link states and errors only), `LinkRepositoryTest.kt`. |
| `app/build.gradle.kts` | edited. `androidx-lifecycle-viewmodel-compose`, `androidx-lifecycle-runtime-compose`, `androidx-hilt-lifecycle-viewmodel-compose`, `kotlinx-coroutines-android`; `testImplementation(libs.kotlinx.coroutines.test)`. |
| `app/.../ZapFastApplication.kt` | edited. `@Inject lateinit var links: LinkRepository`; `onCreate` calls `links.start()` (returns at once). The comment: item 5 moves this to the service. |
| `app/.../MainActivity.kt` | edited. `setContent { MaterialTheme { LinkRoute() } }`. |
| `app/.../link/LinkViewModel.kt` | new. `@HiltViewModel`. `uiState` combines `links.state` with the field text, `pending`, the shown code and the last error. `onNumberChanged(text)`: `phoneDigits(text)`. `onRequestCode()`: `pending = true`, the last error cleared, `links.requestPairingCode(digits)`. `pending` clears on the next `Running(Unlinked(code))` with a code different from the shown one (which becomes the shown code) or on the next error (which becomes the last error). The shown code stays until a newer one arrives. |
| `app/.../link/LinkScreen.kt` | new. `LinkRoute()` (`hiltViewModel()`, `collectAsStateWithLifecycle()`) and stateless `LinkScreen(uiState, onNumberChanged, onRequestCode)`, with `@Preview`s for `Not linked` and for a shown code. |
| `app/.../link/StatusLine.kt` | new. `data class StatusLine(@StringRes val text: Int, val arg: String? = null)`; `fun statusLine(state: CoreState): StatusLine` per the spec's table; `fun phoneDigits(input: String): String = input.filter(Char::isDigit).take(15)`; `fun canRequest(digits: String, pending: Boolean) = digits.length in 8..15 && !pending`. |
| `app/src/main/res/values/strings.xml` | edited. The spec's strings word for word. |
| `app/src/test/kotlin/com/xenostar/zapfast/link/` | new. `StatusLineTest.kt`, `PhoneDigitsTest.kt`, `LinkViewModelTest.kt` (a fake `LinkRepository`). |

**Docs:**

| File | Change |
|---|---|
| `TRD.md` | §4.4: both `[VERIFY@M0]` answered; §4.5: the bridge's `Cargo.lock` is re-seeded from the core's at each submodule bump; §5.1: `CoreConfig` without `device_name`, no `version()` yet, the surface as built; §5.5: events wait in the core's queue (spec Revisions); §5.6: bindings into `src/main/uniffi` from the host library; §6.3: the app starts the core until item 5; §11.1: the `changes` and `instrumented` jobs; §12.1: the key file is `noBackupFilesDir/keys/<service>-<user>.enc`; §12.4: the redaction as built; §15 M0 list: what this change meets and the spec's Concerns; changelog 1.0.6. |
| `PRD.md` | F-ACT-3's copied-text format and F-CON-1's contact-name order as the core has them (read in its `app` and contact code), `[VERIFY@M0]` removed; changelog line. |
| `CLAUDE.md` | Commands: the core-check row replaced by "Instrumented tests: `.\gradlew :core:bridge:connectedDebugAndroidTest` (emulator running, airplane mode on)"; the Build row says `wsl-build-core.ps1 -WithX86` comes first; the Rust row notes that the core builds with the bridge. |
| `docs/system-map.md`, `docs/system-review/10-platform.md` | The bridge, `CoreBridge`, the key store, the screen, the CI jobs; the review's Planned changes row. |
| `docs/changes/004-ffi-bridge/build.md` | new. |

Migrations: none.

### Order of work

Rust steps end with `cargo fmt --all --check`, `cargo clippy --all-targets -- -D warnings` and `cargo test` in
`rust/` passing; Android steps with `.\gradlew spotlessCheck detekt lint test :app:assembleDebug`.

1. **Rust workspace joins the core.** Patches, profiles, the seeded `Cargo.lock`, the `zapfast` dependency (the
   placeholder `bridge_version()` still the only export). Build the host library and `scripts/build-core.sh
   --with-x86`. Compare both locks' `name version` pairs for crates both use: no difference passes; any difference
   stops for the owner. Record in `build.md`.
2. **The Rust surface.** `api.rs`, `map.rs`, `store.rs`, `logging.rs`, `core.rs`, tests. AC-1.
3. **Bindings.** `uniffi-bindgen`, `build-core.sh`; `check-core.sh`, `-CheckCore`, `core.yml` removed. AC-2.
4. **Android build and the bridge module.** Catalog, runner, `checkCoreBuilt`, Spotless exclude, `core:model`
   types, the manifest, `core:bridge` sources.
5. **Repository and screen.** `core:data`, `app`, unit tests. AC-11, AC-12.
6. **Instrumented tests** on the local emulator `zapfast_api35` in airplane mode. AC-4, AC-5.
7. **CI.** `ci.yml`. Push the branch and open the pull request, under the owner's go-ahead given in this session.
   AC-3.
8. **Hands-on** on the OnePlus (the owner types the number). AC-6 to AC-10. Then read F-ACT-3's format and
   F-CON-1's order in the core for AC-14.
9. **Docs** and `build.md`. AC-13, AC-14. `node scripts/check-docs.mjs`.
10. **Review and merge.** The `reviewer` agent on the branch; fixes; merge when CI is green, under the owner's
    go-ahead given in this session.

### Risks

- **Lock drift:** the bridge's lock and the core's can disagree after a submodule bump; step 1's comparison catches
  it now, TRD §4.5's re-seed at each bump afterwards. Riskiest step: 1.
- **UniFFI 0.33 with Kotlin 2.4.21:** the generated code may warn or need a newer JNA; Spotless skips it, detekt
  never reads it, and lint's `NewApi` is ignored for it in `core/bridge/lint.xml` (Decided while building).
- **The emulator in CI:** KVM, boot time, flakiness; `timeout-minutes: 45` and the path filter limit the cost; a
  flaky run is re-run once by hand and noted.
- **The `rust` job grows:** it builds the core for the host twice (bridge tests, core tests) and for Android;
  measured on the first run, recorded in `build.md`.
- **A blocking sink:** the dispatcher waits on Kotlin with no lock held; a stuck collector would stop events, not
  the core. The repository does no I/O while collecting.
- **`Backend::spawn` aborts** if threads cannot be created (`panic = "abort"`): accepted; it would also fail every
  other thread.

### Proof

| Criterion | Shown by |
|---|---|
| AC-1 | `cargo test -p zapfast-ffi`; `cargo clippy --all-targets -- -D warnings` (the lint denied in `map.rs`) |
| AC-2 | `scripts/build-core.sh --with-x86` output; `git status --porcelain` empty |
| AC-3 | the pull request's `rust` job log; `core.yml` absent; the `changes` job's pattern |
| AC-4 | `SmokeTest`: asserts `ConnectivityManager.activeNetwork == null`; `ZapCore.start` with temporary folders and `TempFileSecretStore`; `Connecting` within 60 s and no `Failed`; `shutdown(10000u)` true |
| AC-5 | `KeystoreSecretStoreTest` (`keyAlias = "zapfast_test_wrap"`, a temporary `keysDir`: set, get, delete, get; the file lacks the secret; the alias deleted after); `LostKeyTest` (start with `TempFileSecretStore`, wait for `Connecting`, shut down; start again with `RecordingSecretStore` whose `get` returns `null`; a link `Failed` within 30 s; `set` never called; `archive.db` size and time unchanged; shut down). On the emulator; each test shuts down before the next. |
| AC-6 to AC-10 | hands-on on the OnePlus, in `build.md` (no number, no code written down); AC-10's single start is one "core started" line in logcat |
| AC-11 | `StatusLineTest`, `PhoneDigitsTest`, `LinkViewModelTest`, `LinkRepositoryTest` |
| AC-12 | `gradlew` output; `grep -l 'core:bridge'` over every `build.gradle.kts` |
| AC-13, AC-14 | the TRD and PRD diffs |

Commands: as in "Order of work"; `.\gradlew :core:bridge:connectedDebugAndroidTest` with the emulator running in
airplane mode. Hands-on: the OnePlus, fresh install, status, the owner's own number typed by the owner, Recents,
rotation, logcat. The way back: uninstall the debug app (its archive and key go with it); revert the merge.

### Rejected alternatives

- **The app depending on `core:bridge` directly:** TRD §6.2 allows only `core:data`, `service` and `core:media`;
  the app reaches the core through `LinkRepository`.
- **Bindings from the Android library:** our release profile strips UniFFI's metadata; an unstripped Android
  profile would add a third build, and the host build is already needed for the tests.
- **Wiring `buildRustCore` into `preBuild` now** (the plugin's comment promised it for item 3): CI's `android` job
  has no WSL or NDK and uses `core-artifacts`, and TRD 1.0.2 removed `useCiCore`, the property that told the two
  apart. `checkCoreBuilt` fails clearly instead.
- **A separate workflow for the instrumented test:** it could not use `ci.yml`'s artifacts and would build the core
  again; a `changes` job filters without a third-party action.
- **A bounded queue between the core and the app** (so a slow app slows the core, as TRD §5.5 words it): the core's
  own event channel is unbounded; changing it is a fork change for no gain. Events wait in memory; none is dropped
  (spec, Revisions, owner 2026-11-30).
- **`get -> Result<Option<…>>`:** deferred to item 6 (spec Concerns).

## Decided while building

- **`FfiError`'s field is `reason`, not `message`** (step 4): UniFFI makes each variant a Kotlin exception, and a
  field named `message` clashes with `Throwable.message` (the bridge did not compile). `FfiEvent::Error { message }`
  keeps its name: it is a data class, not an exception.
- **`cargo ndk … --link-libcxx-shared`** in `scripts/build-core.sh` (step 6): the core's H.264 codec
  (`openh264-sys2`) is C++, so `libzapfast_ffi.so` needs the NDK's `libc++_shared.so` at run time. Without it every
  instrumented test failed with `dlopen failed: library "libc++_shared.so" not found`; the flag copies it into each
  ABI's `jniLibs` folder (about 9 MB unstripped per ABI). Linking libc++ statically instead was not tried: it would
  need the codec's build settings changed in the fork.
- **CI, beyond the plan's row** (step 7): the `rust` job also passes `--locked` to `clippy` and `test`, and caches
  `core/zapfast` beside `rust` (the core's tests build in its own target folder). The `instrumented` job also turns
  Wi-Fi and mobile data off and waits 5 s after airplane mode, as the local run did, so `SmokeTest`'s "no active
  network" check does not race the radio.
- **One `TestStores.kt`** in `core:bridge`'s androidTest instead of separate `TempFileSecretStore.kt` and
  `RecordingSecretStore.kt`; it also holds `CollectingSink` and `assertOffline`.
- **`BridgeCredential::get_credential` returns `Ok(None)`**, not itself: `keyring-core` reads `None` as "this
  credential is its own wrapper", and no caller needs more.
- **From the code review** (`reviewer` agent, 2026-12-01): every instrumented test that starts the real core checks
  the network is off in `@Before` (`assertOffline`, which waits up to 15 s for the radio to go down after airplane
  mode: the first CI run after the change failed, so CI now also prints the test results when the job fails), not
  only `SmokeTest`; `KeystoreSecretStore.set` syncs the file
  to disk before the rename; a new pairing request clears the shown code at once (the spec's "a new request replaces
  it"), where the plan kept it until a newer code arrived; the stale `#[allow(dead_code)]` on `map::exposed` removed.
- **`uniffi-bindgen … --no-format`** in `scripts/build-core.sh` (step 3): without it UniFFI runs `ktlint`, which WSL
  does not have, and warns; Spotless skips the generated file anyway.
- **One extra crate in the bridge's lock, `env_filter` 0.1.4** (step 1): `android_logger` 0.15 needs it; the core's
  `env_filter` 2.0.0 is unchanged. Every other crate the two locks share has the same version (652 crates).
- **`logging::filter` and `logging::redacted` carry `#[cfg_attr(not(target_os = "android"), allow(dead_code))]`**
  (step 2): only the Android `init` calls them, and the host build's clippy runs with `-D warnings`; the unit tests
  still exercise both.
- **Lint ignores `NewApi` in the generated bindings** (`core/bridge/lint.xml`, step 5), instead of a baseline: the
  generated cleaner calls `java.lang.ref.Cleaner` (API 33) only after `Class.forName` finds it, and falls back to
  JNA's cleaner on API 31 and 32. An ignore by path survives every regeneration; a baseline keyed to line numbers
  would not.
- **detekt ignores `UnusedPrivateMember` on `@Preview` functions** (`android/config/detekt/detekt.yml`, step 5): the
  link screen's previews are private, as Compose previews usually are.
- **`KeystoreSecretStore` keeps the original exception as the cause** (`initCause`) of the `FfiException.Io` it
  throws (detekt `SwallowedException`). The message still names only the exception's class.
- **JNA 5.19.1 and kotlinx-coroutines 1.11.0**, not 5.17.0 and 1.10.2 (step 5): lint's `NewerVersionAvailable`
  reported both, and CLAUDE.md expects `MissingApplicationIcon` as lint's only warning.
- **`core:data` exposes `core:model` with `api(...)`** rather than `implementation(...)`: `LinkRepository`'s
  signatures use `CoreState`, so its callers need the type.
