# ZapFast for Android — Technical Requirements Document (TRD)

| Field | Value |
|---|---|
| Product | ZapFast for Android (`com.xenostar.zapfast`) |
| Document | TRD v1.0 |
| Companion document | `PRD.md` (requirement IDs `F-*`, `NFR-*` and decision IDs `D-*` refer to it) |
| Owner | XENOSTAR (Mrunal Shah) |
| Status | Locked; items tagged [VERIFY]/[DECIDE] stay open until their milestone (§16) |
| Date | 2026-11-29 |
| Upstream core | `crmne/zapfast` `main` at `3f16d3f` (2026-11-30, 72 commits after v0.21.3; the owner chose current `main` over the tag, change 003), Rust 1.98.0, MIT |

> The TRD owns **how**. When it conflicts with the PRD on **what**, the PRD wins and the TRD is fixed. Technical decisions have IDs `T-xx`. Items marked **[VERIFY@M0]** are assumptions to confirm during the M0 spike; record the result in the changelog (§16). `R-*` risks, priorities `P0`–`P2` and milestones `M0`–`M8` are PRD IDs; PRD §1 and §4.3 explain the product and the linked-device model.

---

## Table of contents

1. Technical decisions
2. System architecture
3. Repository layout
4. Rust core: the `android-core` patch set
5. FFI bridge (`zapfast-ffi`, UniFFI)
6. Android app architecture
7. Android subsystems
8. Design-system implementation (M3 Expressive)
9. Build system and developer environment (Windows + WSL2)
10. Testing strategy
11. CI/CD and release
12. Security and privacy implementation
13. Performance engineering
14. Logging, diagnostics and error handling
15. Technical risks and spike plan
16. Change control

---

## 1. Technical decisions

| ID | Decision | Choice |
|---|---|---|
| T-01 | Core reuse | Compile ZapFast's Rust core (backend, worker, archive, model, calls, voice) **without** its UI or desktop modules, behind a new `core` cargo feature on a fork branch |
| T-02 | FFI | **UniFFI 0.32.x** (proc-macro mode), generating Kotlin bindings. Callback interfaces carry events. Bulk binary data (audio, video, images) goes over dedicated functions, never inside event enums. Rejected: hand-written JNI, which means binding ~200 variants by hand (PRD R-8) |
| T-03 | Event delivery | The Rust dispatcher thread calls Kotlin's `EventSink`, which hands each event to a single reducer with backpressure (blocking `emit`), so no event is dropped. Rejected: `tryEmit` into a bounded `SharedFlow`, which drops events when full |
| T-04 | Process model | Single process. The core lives for the lifetime of `ConnectionService` (the FGS), and the UI binds to the singleton `CoreBridge` |
| T-05 | Source of truth | The core's SQLCipher archive. Kotlin keeps **no message database**; it holds in-memory, paged UI state and DataStore for app-only preferences |
| T-06 | UI | Jetpack Compose with **Compose BOM 2026.11.01**, **Material 3 1.5.0** (`MaterialExpressiveTheme`), **Navigation 3** (1.2.x stable) |
| T-07 | DI and state | Hilt, ViewModel + `StateFlow<UiState>`, Kotlin coroutines and Flows; unidirectional data flow |
| T-08 | Media playback | **AndroidX Media3 (ExoPlayer)** for video, voice notes, GIF-MP4 and audio files. The core only downloads and decrypts to a file |
| T-09 | Images | **Coil 3** (+ `coil-gif` for animated WebP on API 28+); Lottie stickers via **lottie-compose** **[VERIFY@M0: sticker JSON format compatibility]** |
| T-10 | Voice recording | Kotlin `AudioRecord` captures 48 kHz mono PCM to a WAV file in `filesDir/voice/outgoing/`. `send_voice_file(caller, chat, path, quote_id)` has `zapfast-ffi` read the file and call the core's existing `SendVoice`, which encodes Opus (`voice::RATE = 48_000`). Rejected: passing all samples as one `Vec<f32>` (15 minutes is 172.8 MB of float PCM) |
| T-11 | Call audio | Kotlin owns the audio I/O (`AudioRecord`/`AudioTrack` with the voice-communication source and usage, platform AEC/NS/AGC) and exchanges 16 kHz mono `i16` frames of 960 samples with the core's call engine. The core's software AEC (sonora AEC3) stays available as a fallback. Rejected: core audio I/O through cpal, which gets no platform AEC/NS/AGC on Android |
| T-12 | Call video | CameraX `ImageAnalysis` (YUV_420_888 → I420) feeds the core's openh264 encoder; the core decodes the remote H.264 to I420, rendered via OpenGL ES in a `GLSurfaceView`/`AndroidExternalSurface`. Rejected for now: MediaCodec, since the core's encoder is openh264; MediaCodec stays the TR-3 fallback |
| T-13 | Telecom | **androidx.core:core-telecom** `CallsManager` (self-managed VoIP calls) |
| T-14 | Background | FGS type **`remoteMessaging`** for the connection (no Android 15 timeout; allowed from `BOOT_COMPLETED`). While in a call: `phoneCall` + `microphone` (+ `camera` for video). Rejected: `dataSync`, which has the Android 15 timeout |
| T-15 | Secrets | The archive key is 32 random bytes, wrapped by an Android Keystore AES-256-GCM key in the TEE (not StrongBox: it adds latency at every cold start and no protection while user authentication is not required) and supplied to the core via a custom `keyring_core` credential store |
| T-16 | ABIs | Release: `arm64-v8a` only. Debug/CI test builds: `arm64-v8a` + `x86_64` (emulator), so CI instrumented tests run on x86_64 emulators (D-15, D-26) |
| T-17 | Rust builds | **WSL2 (Ubuntu 24.04)** on the Windows dev machine and Linux on CI, via `cargo-ndk`. Never native Windows (D-24) |
| T-18 | SDK levels | `minSdk 31`, `targetSdk 37`, Kotlin ≥ 2.2. `compileSdk 37.1` (`release(37) { minorApiLevel = 1 }`): Compose 1.13 in BOM 2026.11.01 refuses 37.0 (decided by the scaffold, TR-002; set in `android/build-logic`) |
| T-19 | Settings storage | Jetpack **DataStore (Proto)** for app-only preferences; core-owned settings go through core commands. A single value may use a typed `DataStore` with a hand-written serializer and no protobuf: the linked flag, `filesDir/datastore/connection.pb`, one byte (change 006) |
| T-20 | Icons | Material Symbols Rounded, vendored as vector drawables (filled and outlined) |
| T-21 | Font | Roboto Flex variable TTF bundled in `res/font` (OFL) |

## 2. System architecture

```
┌──────────────────────────── Android process: com.xenostar.zapfast ─────────────────────────────┐
│                                                                                                 │
│  ┌─────────────── UI layer (Compose, M3E) ───────────────┐   ┌──── System integration ───────┐ │
│  │ MainActivity (single) · Navigation 3 · Screens        │   │ ConnectionService (FGS)       │ │
│  │ ViewModels (StateFlow<UiState>)                        │   │ CallService / Telecom         │ │
│  └───────────────────────────┬────────────────────────────┘   │ NotificationController        │ │
│                              │                                │ ShareActivity, BootReceiver   │ │
│  ┌───────────────────────────▼────────────────────────────┐   │ NetworkMonitor                │ │
│  │ Data layer (Kotlin)                                     │◄──┤                               │ │
│  │ Repositories: Chats, Messages, Media, Calls, Settings… │   └───────────────────────────────┘ │
│  │ In-memory stores + paging; DataStore (app prefs)       │                                     │
│  └───────────────────────────┬────────────────────────────┘                                     │
│                              │ CoreBridge (Hilt @Singleton)                                      │
│  ┌───────────────────────────▼────────────────────────────┐                                     │
│  │ Kotlin bindings (UniFFI-generated)                      │                                     │
│  └───────────────────────────┬────────────────────────────┘                                     │
│ ═════════════════════════════╪══════════════ JNI / libzapfast_ffi.so ══════════════════════════ │
│  ┌───────────────────────────▼────────────────────────────┐                                     │
│  │ zapfast-ffi (Rust): ZapCore object, FFI types,          │                                     │
│  │ command/event mapping, media & audio pumps, keystore    │                                     │
│  │ credential store, android_logger                        │                                     │
│  └───────────────────────────┬────────────────────────────┘                                     │
│  ┌───────────────────────────▼────────────────────────────┐                                     │
│  │ zapfast (feature "core"): Backend → tokio runtime thread│                                     │
│  │ worker · archive (SQLCipher) · model · calls · voice    │                                     │
│  │ whatsapp-rust (protocol, Signal, VoIP) · rustls · ureq  │                                     │
│  └────────────────────────────────────────────────────────┘                                     │
└─────────────────────────────────────────────────────────────────────────────────────────────────┘
                                   │ WebSocket/TLS, media HTTPS
                                   ▼
                        WhatsApp servers  ⇄  primary phone
```

Data flow:

- **UI → core:** ViewModel → Repository → `CoreBridge.send(FfiCommand)` → `Backend::send(Command)` (non-blocking).
- **Core → UI:** `Event` → `zapfast-ffi` maps it to `FfiEvent` → `EventSink.onEvent()` on the dispatcher thread → `SharedFlow<FfiEvent>` → repositories reduce events into `StateFlow`s → ViewModels → Compose.
- **Queries:** a page of messages, media, search hits and similar are requested with a command; the repository merges the reply events by message ID like any other event (§5.4).

## 3. Repository layout

The private GitHub repo is `Mrunal-Shah7/whatsapp-expressive`.

```
whatsapp-expressive/
├── PRD.md
├── TRD.md
├── core/
│   └── zapfast/                 # git submodule → github.com/Mrunal-Shah7/zapfast @ branch android-core
├── rust/
│   ├── Cargo.toml               # workspace: zapfast-ffi (path dep on ../core/zapfast)
│   ├── rust-toolchain.toml      # 1.98.0 + aarch64-linux-android, x86_64-linux-android
│   ├── uniffi-bindgen/          # binary crate for `cargo run -p uniffi-bindgen` (§5.6)
│   └── zapfast-ffi/
│       ├── Cargo.toml           # crate-type = ["cdylib"]; uniffi 0.32
│       └── src/
│           ├── lib.rs           # uniffi::setup_scaffolding!(), ZapCore
│           ├── types/           # FfiChat, FfiMessage, FfiCommand, FfiEvent…
│           ├── map/             # Command/Event ⇄ Ffi* conversions
│           ├── audio.rs         # call & voice PCM pumps
│           ├── video.rs         # camera I420 in / remote I420 out
│           ├── keystore.rs      # keyring_core store backed by Kotlin callback
│           └── log.rs           # android_logger + redaction
├── android/
│   ├── settings.gradle.kts
│   ├── gradle/libs.versions.toml
│   ├── build-logic/             # convention plugins (android-app, android-library, compose, hilt, rust)
│   ├── app/                     # Application, MainActivity, nav graph, DI root, manifest
│   ├── core/
│   │   ├── bridge/              # generated UniFFI Kotlin + CoreBridge + jniLibs
│   │   ├── model/               # Kotlin domain models (pure Kotlin)
│   │   ├── data/                # repositories, paging, DataStore
│   │   ├── designsystem/        # theme, shapes, type, motion, M3E wrappers, custom components
│   │   ├── media/               # Media3 player pool, Coil setup, voice recorder
│   │   ├── notifications/       # channels, MessagingStyle builder, shortcuts
│   │   ├── security/            # Keystore wrapper, app lock, biometric
│   │   ├── samples/             # the design's sample chats, for tests and the debug sample host
│   │   └── testing/             # FakeCoreBridge, test rules
│   ├── feature/
│   │   ├── onboarding/
│   │   ├── chats/
│   │   ├── conversation/
│   │   ├── chatinfo/
│   │   ├── mediaviewer/
│   │   ├── updates/
│   │   ├── calls/
│   │   ├── settings/
│   │   ├── share/
│   │   └── lock/
│   ├── service/                 # ConnectionService, CallService, BootReceiver, NetworkMonitor
│   └── benchmark/               # Macrobenchmark + BaselineProfile generator
├── scripts/
│   ├── build-core.sh            # cargo ndk build + uniffi-bindgen (runs in WSL2/Linux)
│   ├── wsl-build-core.ps1       # Windows wrapper → wsl.exe
│   └── sync-upstream.sh         # rebase android-core on upstream main
├── assets-src/                  # doodle SVG sources, shape illustrations
└── .github/workflows/
    ├── ci.yml
    └── release.yml
```

## 4. Rust core: the `android-core` patch set

### 4.1 Why a patch is needed

`zapfast`'s library crate (`src/lib.rs`) unconditionally compiles UI and desktop modules (`ui`, `app`, `theme`, `demo`, tray, titlebar and so on) and depends on `eframe`/`winit`/`glow`, `rfd`, `arboard`, `fastframe-{tray,titlebar,dock,autostart,instance,shell,update,desktop,notifications,power}` and `directories`. Several of these don't build for `aarch64-linux-android`, or make no sense there. The worker and calls code also touch a few desktop APIs:

| Desktop coupling found in core paths | Count | Android replacement |
|---|---|---|
| `rfd::FileDialog` (the 10 `Pick*` commands, `SaveAttachmentAs`, `SaveAttachments`, `ExportChat`) | 13 sites | Not used. Kotlin pickers supply paths through `SendFiles` and similar; the 13 commands are compiled out under `core` (change 003); chat export passes a destination instead (item 27) |
| `fastframe_shell::Waker` (pulls `eframe`) | backend | Under `core`, `core_waker::Waker`: an optional `Arc<dyn Fn() + Send + Sync>` the embedder supplies (no-op without one; change 003) |
| `fastframe_audio::*` (cpal devices) in `call_audio`, `audio` | ~30 sites | Stays in the `core` build: fastframe-audio, rodio and cpal build for Android (change 003). The app does not use it until items 14 and 25, which choose between it and a `CallAudioIo` trait (Android impl = FFI frame pumps, §7.10) |
| `egui::ColorImage` in events (avatars, call video, previews) | 6 sites | Keep the pure-Rust `egui` crate (no windowing) as a data-types dependency; `zapfast-ffi` converts to PNG files or I420 buffers |
| `directories::ProjectDirs` in `paths::AppDirs::discover` | 1 | Use the existing `AppDirs::under(root)` with Android's `filesDir`/`cacheDir` (supplied by Kotlin); `directories` itself stays (through `fastframe-fonts`) and builds for Android (change 003) |
| `keyring-core` platform stores (`archive/encryption.rs::platform_store`) | 1 | Under `core`, `platform_store()` returns the store `zapfast-ffi` installs with `keyring_core::set_default_store` (§12.2); with none installed the archive does not open and no key is made (change 003) |
| Camera (`camera.rs`: linuxvideo/nokhwa) | 1 module | An Android branch in `camera.rs` lists and opens no camera (change 003); frames arrive from Kotlin with item 26 (§7.10) |
| `media_pause`, `autostart`, `single_instance`, `opener`, `clipboard`, `notify`, `updates` | modules | Compiled out; Android-native equivalents in Kotlin |

### 4.2 Patch design (kept minimal and rebase-friendly)

1. **Cargo features** in `core/zapfast/Cargo.toml`:
   ```toml
   [features]
   default = ["desktop"]
   desktop = ["dep:eframe", "dep:rfd", "dep:arboard", "dep:fastframe-tray", …]  # everything UI/desktop
   core = []   # protocol + archive + model + calls + voice, no UI
   ```
   Desktop-only dependencies become `optional = true` and are listed under `desktop`.
2. **Module gating** in `src/lib.rs`: `#[cfg(feature = "desktop")]` on `ui`, `app`, `account`, `demo`, `macos`, `autostart`, `single_instance`, `clipboard`, `opener`, `notify`, `updates`, `media_pause`, `backdrop`, `appearance`, `a11y`, `announcer` (found by `cargo check --no-default-features --features core --target aarch64-linux-android`, change 003). `theme`, `camera` and `wallpaper` stay: `settings` and `markup` need `theme`'s types (its title-bar parts are gated), `calls` needs `camera` (an Android branch lists none). The items the backend shared with the window (`PAGE`, `AttachmentId`, `ComposerMention`, the view-once photo check) moved to `shared.rs`; a core-only stand-in `app` re-exports them, so the backend's paths are unchanged.
3. **Command gating:** the 13 file-dialog commands (`Pick*`, `SaveAttachmentAs`, `SaveAttachments`, `ExportChat`), `CheckForUpdates`/`InspectUpdate`/`DownloadUpdate`/`InstallUpdate`, `OpenLog`, and the events `UpdateAvailable`/`UpdateSupport`/`UpdateProgress`/`UpdateDownloaded`/`UpdateInstalling` get `#[cfg(feature = "desktop")]`, along with their worker arms.
4. **Seams instead of forks of logic:** `Waker` (change 003); the archive key's store through `keyring-core`'s installable default store, so no `CredentialStoreProvider` trait (change 003); `CameraSource` with item 26, and `CallAudioIo` with items 14 and 25 if they choose it. Desktop behaviour stays unchanged, checked by the upstream tests under the `desktop` feature.
5. **`[[bin]]`** gets `required-features = ["desktop"]`, as do the tests that need the binary, macOS packaging or the window (`update_flags`, `packaging_macos`, `macos_menu`).
6. No behavior changes to protocol, archive or worker logic. Any bug fix goes into a separate commit labeled `fix:` in the fork. Nothing is proposed upstream for now (PRD D-01).

### 4.3 Toolchain constraints

- Rust **1.98.0**, pinned by upstream's `rust-toolchain.toml`. Targets: `aarch64-linux-android` and `x86_64-linux-android` (test builds).
- `rusqlite` with feature `bundled-sqlcipher-vendored-openssl`: OpenSSL is built by `openssl-src` with the NDK clang. This needs `perl` and `make` on the host, which is why Rust builds run in WSL2/Linux only (T-17).
- `openh264-sys2` builds from source with the NDK toolchain (verified at M0 with NDK r30, change 003). Fallback, not needed: `default-features = false` with prebuilt libopenh264 for Android, or a MediaCodec path (§15).
- `whatsapp-rust` features stay as upstream: `sqlite-storage`, `tokio-transport`, `tokio-runtime`, `ureq-client`, `tokio-native`, `voip`.
- Release profile for `zapfast-ffi`: `opt-level = 3`, `lto = "thin"`, `codegen-units = 1`, `strip = "symbols"` (debug info is kept separately for symbolication), `panic = "abort"` (a panic on any thread, including the tokio and dispatcher threads, ends the process, which `START_STICKY` restarts; §14).

### 4.4 Android-specific runtime needs

- The JavaVM and an Android Context (checked at M0, change 004): two dependencies need them, and nothing reaches either yet. cpal's Android backend, compiled into the `core` build, needs the JavaVM when it opens or lists audio devices (items 14 and 25); `reqwest`'s platform certificate verifier needs both (see TLS below). The core starts, connects and requests a pairing code on a device without them (change 004, AC-4 and AC-6). UniFFI loads the library through JNA, so `JNI_OnLoad` never runs; the first item that needs one adds an explicit `init_android(context)` export.
- TLS (checked at M0, change 004): `rustls` with the `ring` provider. `ureq` (the WhatsApp version check and downloads) uses bundled `webpki-roots`, so the WhatsApp connection needs no system CA store; it works on a device (change 004, AC-6). `reqwest` (link previews) verifies through the platform (`rustls-platform-verifier`), which on Android needs the JavaVM and an app context; the item that brings link previews initialises it, or changes the fork to bundled roots.
- DNS and sockets work through the NDK's libc; `core:bridge`'s manifest declares `INTERNET` and `ACCESS_NETWORK_STATE`. A process started behind the lock screen gets no network until the device wakes (the version check fails and retries; change 004); the foreground service (item 5) is what keeps it reachable.
- The core's H.264 codec (`openh264-sys2`) is C++: `libzapfast_ffi.so` needs the NDK's `libc++_shared.so`, which `scripts/build-core.sh` copies beside it (`cargo ndk --link-libcxx-shared`).

### 4.5 Upstream sync process

- `Mrunal-Shah7/zapfast`: `main` mirrors `crmne/zapfast` `main`; `android-core` = `main` + patch commits (target ≤ 15 commits).
- `scripts/sync-upstream.sh`: fetch upstream, rebase `android-core`, run `cargo test --no-default-features --features core` on the host and `cargo ndk check`, then push. Afterwards bump the submodule pointer in `whatsapp-expressive` in a PR, and in the same PR re-seed `rust/Cargo.lock` from the core's lock (copy it, then let cargo add the bridge's own crates), so both build the same versions.
- Cadence: monthly, or immediately when WhatsApp breaks login or messaging (upstream fixes land fast).
- About screen (F-SET-11) shows the submodule commit, embedded at build time through `BuildConfig`.

## 5. FFI bridge (`zapfast-ffi`, UniFFI)

### 5.1 Object model

Excerpt: the main object and its bulk-data functions. Commands and events are listed in §5.3. Built so far (change 004): `CoreConfig` without `device_name` (the core names the device itself), `EventSink`, `SecretStore`, and `ZapCore.start`, `send` and `shutdown`, with `FfiCommand::PairWithPhone` and `FfiEvent::{Link, Error}`; change 006 adds `FfiCommand::Reconnect`, and `shutdown` now delivers every event the core sent before it stopped (the dispatcher reads `stopping` before it polls); `version()` and the bulk-data functions come with the items that need them. `FfiError`'s variants carry `{ reason: String }`: a field named `message` clashes with Kotlin's `Throwable.message`.

```rust
#[derive(uniffi::Record)]
pub struct CoreConfig {
    pub files_dir: String,        // Context.filesDir/zapfast
    pub cache_dir: String,        // Context.cacheDir/zapfast
    pub log_level: LogLevel,
}

#[uniffi::export(callback_interface)]
pub trait EventSink: Send + Sync {
    fn on_event(&self, event: FfiEvent);
}

#[uniffi::export(callback_interface)]
pub trait SecretStore: Send + Sync {          // backed by Android Keystore (§12.2)
    fn get(&self, service: String, user: String) -> Option<Vec<u8>>;
    fn set(&self, service: String, user: String, secret: Vec<u8>) -> Result<(), FfiError>;
    fn delete(&self, service: String, user: String) -> Result<(), FfiError>;
}

#[derive(uniffi::Object)]
pub struct ZapCore { /* Backend, dispatcher, pumps */ }

#[uniffi::export]
impl ZapCore {
    #[uniffi::constructor]
    pub fn start(config: CoreConfig, sink: Box<dyn EventSink>, secrets: Box<dyn SecretStore>)
        -> Result<Arc<Self>, FfiError>;
    pub fn send(&self, command: FfiCommand);                 // fire-and-forget; queries too (§5.4)
    pub fn shutdown(&self, deadline_ms: u32) -> bool;
    // bulk/real-time data paths (never via FfiCommand):
    pub fn send_voice_file(&self, caller: String, chat: String, path: String, quote_id: Option<String>) -> Result<(), FfiError>; // WAV in filesDir (T-10)
    pub fn call_push_mic(&self, frame: Vec<i16>);            // 960 samples @16 kHz
    pub fn call_pull_speaker(&self) -> Vec<i16>;             // 960 samples, zero-filled if starved
    pub fn call_push_camera(&self, frame: FfiI420Frame);
    pub fn call_latest_remote_frame(&self) -> Option<FfiI420Frame>; // polled ≤ 30 fps (§7.10)
    pub fn version(&self) -> FfiVersion;                     // app/core commit, whatsapp-rust rev
}
```

### 5.2 Type mapping rules

- `ChatId` → `String` (the JID string). Message ID → `String`. Timestamps → `i64` epoch millis.
- `PathBuf` → `String` (absolute path inside `filesDir`/`cacheDir`).
- `egui::ColorImage` → written to an image file in `cache_dir/images/<hash>.png` (avatars, previews), with the path passed in the event. Call video frames go through the video pump instead (§7.10).
- Large `Vec<Chat>`/`Vec<Message>` events are passed as-is (UniFFI serializes them into a RustBuffer); TR-4 measures the cost before anything is split.
- Errors → `FfiError` (`#[derive(uniffi::Error)]`) with variants: `Io`, `Crypto`, `NotLinked`, `Protocol`, `Timeout`, `Invalid`, `Internal`.
- Enums with data → `#[derive(uniffi::Enum)]`. **Mirror types**: `zapfast-ffi` defines `FfiCommand`/`FfiEvent` mirroring only the variants Android uses. `map/` holds exhaustive `match` conversions, so a new upstream variant breaks the build (intentional) until it's mapped or explicitly ignored.

### 5.3 Command/Event coverage (FFI surface)

| Group | Commands (core) | Events (core) | PRD |
|---|---|---|---|
| Link | `PairWithPhone`, `Relink`, `Unlink`, `Reconnect`, `SetOnline`, `Shutdown` | `Link(LinkStatus)`, `SyncProgress`, `Syncing`, `Me`, `Offline` | F-ONB-* |
| Chats | `EnsureChat`, `SetPinned`, `SetMuted`, `SetArchived`, `SetFavorite`, `SetLocked`, `MarkRead`, `MarkUnread`, `ClearChat`, `DeleteChat`, `SaveDraft`, `SetChatLabels` | `Chats`, `ChatUpdated`, `ChatRemoved`, `ChatCleared`, `Drafts`, `Labels`, `Presence`, `Typing` | F-CHL-*, F-ORG-* |
| Messages | `LoadChat`, `LoadUntil`, `FetchOlder`, `ReloadHistory`, `SendText`, `EditText`, `React`, `Revoke`, `DeleteLocal`, `Forward`, `SetStar`, `SetMessagePinned`, `LoadPins`, `WatchReceipts`, `ReplyInteractive`, `Composing`, `FetchLinkPreview` | `Messages`, `Incoming`, `MessageUpdated`, `MessageDeleted`, `Receipts`, `Read`, `Sent`/`SendRefused`, `OlderFetched`, `HistoryUnavailable`, `LinkPreview`, `Pins`, `PinChanged`, `StarChanged`, `ForwardLimit`, `QuoteUnavailable` | F-CNV-*, F-ACT-*, F-CMP-* |
| Media | `SendFiles`, `SendImage`, `Download`, `DownloadMotion`, `LoadChatMedia`, `SaveAttachments`, `ClearMediaCache`, `SetDownloadFolder` (unused), `SendLocation` | `Media`, `Downloaded`, `DownloadProgress`, `UploadProgress`, `UploadEnded`, `ChatMedia`, `Motion`, `AttachmentMissing` | F-MED-* |
| Voice | (`send_voice_file` fn), `MarkPlayed`, `SetChatVoiceSpeed` | `Voice(waveform)` | F-VOI-* |
| Stickers/GIF | `SendSticker`, `SendStickerPack`, `SaveSticker`, `ForgetSticker`, `AddStickerPack`, `DeleteStickerPack`, `ImportStickerUrl`, `MakeSticker`, `ViewStickerPack`, `SearchGifs`, `FetchGifAnimation`, `SendGif`, `RemoveRecentSticker` | `Stickers`, `StickerPackPreview`, `RecentStickers`, `Gifs`, `GifAnimated` | F-STK-* |
| Polls | `CreatePoll`, `VotePoll`, `RefreshPoll` | `PollCreated`, `PollVoted`, poll updates via `MessageUpdated` | F-POL-* |
| Groups | `CreateGroup`, `AddGroupMembers`, `ChangeGroupMember`, `LeaveGroup`, `SetGroupName`, `SetGroupDescription`, `SetGroupPicture`, `SetGroupPermission`, `GroupInviteLink`, `PreviewInvite`, `JoinInvite` | `GroupCreated`, `GroupInfo*`, `GroupMemberChanged`, `GroupMembersAdded`, `GroupPermissionSaved`, `GroupInviteLink`, `InvitePreview`, `InviteJoined` | F-GRP-* |
| Search | `SearchMessages`, `SearchChatMessages`, `LoadStarred` | `SearchHits`, `ChatHits`, `StarredList` | F-ORG-* |
| Calls | `StartCall`, `AnswerCall`, `DeclineCall`, `HangupCall`, `SetCallMuted`, `SetCallCamera`, `LoadCallLog` | `Call(CallUpdate)`, `PhoneOnlyCall`, `CallVideo`, `CallLog` | F-CAL-* |
| Privacy | `FetchAccountPrivacy`, `SetAccountPrivacy`, `FetchBlocklist`, `SetBlocked`, `SetDisappearingTimer`, `ReceiptsPrivacy` | `AccountPrivacy*`, `Blocklist`, `Blocked`, `Timer*`, `ReceiptsPrivacy` | F-SEC-* |
| Profile/contacts | `SetProfile`, `SetProfilePicture`, `ApplyPictureEdit`, `FetchAvatar`, `NewContact`, `SaveContact`, `LearnNumbers` | `Avatar`, `Contacts`, `ContactReady`, `ContactFailed`, `Name`, `Picture` | F-SET-1, F-CON-* |
| Export | `ExportChat`, `CancelChatExport`, `SetChatExportAllowed` | `ChatExportProgress`, `ChatExportFinished` | F-EXP-* |
| Channels | (channel mutes, newsletter loading as exposed by the core) **[VERIFY@M0]**: the commands and events for followed channels | `ChannelNames`, channel message events | F-UPD-* |
| Storage/net | `LoadStorageStats`, `SetHistoryPrefetch`, `SetProxy` | `StorageStats` | F-SET-5, F-SET-8 |

The list is derived from `src/backend.rs` at v0.21.3. The authoritative mapping lives in `rust/zapfast-ffi/src/map/` and is reviewed at each upstream sync.

Not yet located in `backend.rs` **[VERIFY@M0]**: delete a call-log entry (F-CAL-1), report (F-ACT-5), reorder sticker packs (F-STK-3), label create/rename/delete (F-ORG-3), `StartOverArchive` (§12.2).

### 5.4 Queries

Removed (EGM review, 2026-11-29): there are no correlated futures. Queries (`LoadChat`, `LoadChatMedia`, `SearchMessages`, `LoadCallLog`, `LoadStarred`, `LoadStorageStats`) are ordinary commands, and repositories merge the reply events by ID (§6.4). **[VERIFY@M0]**: each reply event (`Messages`, `ChatMedia`, `SearchHits`, `CallLog`, `StarredList`, `StorageStats`) carries the chat or query it answers.

### 5.5 Threading

- `Backend::spawn` runs the tokio runtime on its own thread (upstream behavior).
- The event dispatcher is one Rust thread. It drains the backend's event channel and calls `EventSink.on_event` sequentially, so ordering is preserved. `on_event` may block, since the dispatcher is its own thread: it calls `runBlocking { events.emit(event) }` on a `MutableSharedFlow` that never drops. The core's event channel has no limit, so while a consumer is slow its events wait there in memory; none is lost (change 004, spec Revisions). As built in change 004: the link status goes to `CoreBridge.state`, a `StateFlow` (the latest status is what matters), and errors to a `SharedFlow` without replay, so an error raised while no screen collects is dropped; the repositories that must not lose events (messages, chats) subscribe before `ZapCore.start` when they arrive. The repositories that hold state are app-scoped and subscribe before `ZapCore.start`. `CoreBridge.stop` is a suspending call that runs on the bridge's lifecycle dispatcher (one start or stop at a time, in call order, on IO worker threads), never on the main thread, so the sink's blocking emit cannot hang it; `send` goes through its own ordered dispatcher and never blocks the caller (change 006). `on_event` catches and logs any Kotlin exception.
- Audio pumps use lock-free ring buffers (`rtrb`, already in the tree). `call_push_mic`/`call_pull_speaker` never block longer than 1 ms.

### 5.6 Binding generation

`scripts/build-core.sh` (as built in change 004):

```bash
cargo ndk -t arm64-v8a ${WITH_X86:+-t x86_64} -P 31 -o android/core/bridge/src/main/jniLibs \
      --link-libcxx-shared build --release --locked -p zapfast-ffi
cargo build --locked -p zapfast-ffi                       # host, debug: unstripped
cargo run --locked -p uniffi-bindgen -- generate --library "$CARGO_TARGET_DIR/debug/libzapfast_ffi.so" \
      --language kotlin --no-format --out-dir android/core/bridge/src/main/uniffi
```

The Kotlin bindings come from the host library: the release profile strips UniFFI's metadata symbols, and the host build is needed for the tests anyway. `--no-format` skips ktlint, which the build hosts do not have. `core:bridge` adds `src/main/uniffi` as a source folder; Spotless and detekt skip it, and lint ignores `NewApi` in it (`core/bridge/lint.xml`: the generated cleaner checks for `java.lang.ref.Cleaner` at run time). Nothing generated is checked in: the bindings and `.so` files are always built in WSL (locally) or on Linux CI, so there is one build path. Both output folders are git-ignored, and `checkCoreBuilt` fails the Gradle build with the command to run when either is empty.

## 6. Android app architecture

### 6.1 Stack and versions

Exact versions are pinned in `gradle/libs.versions.toml` at M0 and bumped by PR after a monthly check.

| Area | Library | Version policy |
|---|---|---|
| Language | Kotlin 2.2+ (K2), Compose compiler plugin | Latest stable at M0 |
| Build | AGP latest stable supporting compileSdk 37; Gradle wrapper matching | Latest stable |
| JDK | 21 (Android Studio's bundled JBR) | Fixed |
| Compose | BOM **2026.11.01**; Material 3 **1.5.0**; material3-adaptive (not used for layout; phones only) | Fixed at start |
| Colour | `com.materialkolor:material-color-utilities` **6.1.0** (Google's Material Color Utilities, republished; change 024) | Pinned: a new version may change colours |
| Navigation | `androidx.navigation3` **1.2.x** | Stable |
| Lifecycle/ViewModel | androidx.lifecycle latest stable (`viewmodel-navigation3` integration) | Stable |
| DI | Hilt (Dagger) + `hilt-lifecycle-viewmodel-compose` | Stable |
| Async | kotlinx-coroutines | Stable |
| Serialization | kotlinx-serialization (nav keys); Proto DataStore via protobuf-lite (T-19) | Stable |
| Storage | DataStore | Stable |
| Images | Coil 3 (+ coil-gif, coil-video for thumbnails) | Stable |
| Media | Media3 ExoPlayer + media3-ui-compose | Stable |
| Camera | CameraX (camera2, lifecycle, view) | Stable |
| Telecom | androidx.core:core-telecom | Stable |
| Biometric | androidx.biometric | Stable |
| Emoji | androidx.emoji2 + emoji2-emojipicker | Stable |
| Lottie | com.airbnb.android:lottie-compose | Stable |
| Photo picker | ActivityResultContracts.PickVisualMedia / PickMultipleVisualMedia | Platform |
| Testing | JUnit4, kotlinx-coroutines-test, Turbine, MockK, Robolectric, Roborazzi, Compose UI test, Espresso, UIAutomator, Macrobenchmark, ProfileInstaller | Stable |
| Static analysis | Android Lint, Detekt, ktlint (via Spotless) | Stable |

### 6.2 Layering rules

1. `feature:*` modules depend on `core:designsystem`, `core:model` and `core:data`. **Never** on `core:bridge` directly.
2. `core:data` is the only consumer of `core:bridge` for app state. Two exceptions call `CoreBridge` directly: `service/` (`ConnectionService` and `CallService` for the core's lifecycle, `NotificationActionReceiver` for reply and mark-read) and `core:media` (the call audio and video pumps and voice sending). Repositories expose domain models (`core:model`), never UniFFI types, and no `feature:*` code sees a UniFFI type.
3. `core:model` is pure Kotlin (no Android), which makes it unit-testable on the JVM.
4. ViewModels expose `StateFlow<XxxUiState>` (immutable data classes, `@Immutable`) and take UI intents as functions. One-off effects (snackbar, navigation) go through a `Channel<Effect>` consumed with `LaunchedEffect`.
5. Compose screens are split into `XxxRoute` (collects state, wires the ViewModel) and `XxxScreen` (stateless, previewable, screenshot-tested).

### 6.3 Core lifecycle

```
Application.onCreate
  └─ starts nothing; CoreBridge (Hilt singleton) waits
MainActivity.onStart, BootReceiver (BOOT_COMPLETED, MY_PACKAGE_REPLACED; only when linked), or a sticky restart
  └─ ConnectionService.onStartCommand
        └─ startForeground(type = remoteMessaging on API 34+) → CoreBridge.start()
              └─ ZapCore.start(config, sink, secretStore)  (one per process)
Not linked and ZapFast off screen for 60 s → CoreBridge.stop(); the service stops
A stop that misses its 10 s deadline → CoreState.Failed; the process ends after the service stops
```

- If the user hasn't linked yet, the service runs only while ZapFast's screen is open (onboarding, once item 6 builds it) and stops 60 s after it leaves. After linking, it runs always (D-12). "Linked" is remembered in `connection.pb` (T-19): set on `Connected`, cleared on `Unlinked` or `LoggedOut` (change 006).
- `CoreBridge.state: StateFlow<CoreState>` (Stopped, Starting, Running(link), Failed(error)) drives the connection UI (F-CHL-9).
- Only the service starts the core (change 006); `LinkRepository` has no `start`.

### 6.4 State management for messages (paging)

- `MessageRepository` keeps a per-open-chat `ConversationStore`: an ordered `List<MessageItem>` window, plus `hasOlder` and `loadingOlder`.
- Initial load: send `LoadChat { chat, before: None }`; the latest page (core page size) arrives as a `Messages` event. Scrolling near the top sends `LoadChat { chat, before: <key of the first message> }`. The store merges pages by message ID.
- Jumping to a message (search hit, quote, starred, notification) replaces the window with the `LoadUntil` result around the target. When the archive is exhausted, `FetchOlder(explicit = true)` asks the phone, and `OlderFetched`/`HistoryUnavailable` events update the state.
- Live events (`Incoming`, `MessageUpdated`, `MessageDeleted`, `Receipts`, `Sent`) are reduced into the open store and the chat-list store.
- The window is capped at 2,000 items; the far end is trimmed when exceeded.
- `LazyColumn(reverseLayout = true)` with stable keys (message ID) and `contentType` per bubble kind. Precomputed `AnnotatedString`s (markup parsing) are cached in an LRU keyed by message ID and edit version.

### 6.5 Navigation 3

- Typed `@Serializable` keys: `ChatsKey`, `UpdatesKey`, `CallsKey`, `SettingsKey`, `ConversationKey(chatId, focusMessageId?)`, `ChatInfoKey(chatId)`, `MediaViewerKey(chatId, messageId)`, `InCallKey(callId)`, and so on.
- A top-level back stack per tab (state saved), with predictive back handled by `NavDisplay`. Scene strategy: a single pane (phones only).
- Deep links (notifications, `wa.me`, invite links, shortcuts) are parsed in `MainActivity` and turned into a back stack `[ChatsKey, ConversationKey(...)]`.

## 7. Android subsystems

### 7.1 Manifest essentials

```xml
<uses-permission android:name="android.permission.INTERNET"/>
<uses-permission android:name="android.permission.ACCESS_NETWORK_STATE"/>
<uses-permission android:name="android.permission.POST_NOTIFICATIONS"/>
<uses-permission android:name="android.permission.FOREGROUND_SERVICE"/>
<uses-permission android:name="android.permission.FOREGROUND_SERVICE_REMOTE_MESSAGING"/>
<uses-permission android:name="android.permission.FOREGROUND_SERVICE_PHONE_CALL"/>
<uses-permission android:name="android.permission.FOREGROUND_SERVICE_MICROPHONE"/>
<uses-permission android:name="android.permission.FOREGROUND_SERVICE_CAMERA"/>
<uses-permission android:name="android.permission.FOREGROUND_SERVICE_MEDIA_PLAYBACK"/>
<uses-permission android:name="android.permission.RECEIVE_BOOT_COMPLETED"/>
<uses-permission android:name="android.permission.REQUEST_IGNORE_BATTERY_OPTIMIZATIONS"/>
<uses-permission android:name="android.permission.WAKE_LOCK"/>
<uses-permission android:name="android.permission.RECORD_AUDIO"/>
<uses-permission android:name="android.permission.CAMERA"/>
<uses-permission android:name="android.permission.MODIFY_AUDIO_SETTINGS"/>
<uses-permission android:name="android.permission.BLUETOOTH_CONNECT"/>
<uses-permission android:name="android.permission.MANAGE_OWN_CALLS"/>
<uses-permission android:name="android.permission.USE_FULL_SCREEN_INTENT"/>
<uses-permission android:name="android.permission.USE_BIOMETRIC"/>
<uses-permission android:name="android.permission.VIBRATE"/>
<uses-permission android:name="android.permission.ACCESS_COARSE_LOCATION"/>
<uses-permission android:name="android.permission.ACCESS_FINE_LOCATION"/>

<!-- data_extraction_rules excludes everything -->
<application android:allowBackup="false"
    android:dataExtractionRules="@xml/data_extraction_rules"
    android:enableOnBackInvokedCallback="true" … >
  <service android:name=".service.ConnectionService"
      android:foregroundServiceType="remoteMessaging" android:exported="false"/>
  <service android:name=".service.CallService"
      android:foregroundServiceType="phoneCall|microphone|camera" android:exported="false"/>
  <service android:name=".core.media.voice.VoicePlaybackService"
      android:foregroundServiceType="mediaPlayback" android:exported="false"/>
  <receiver android:name=".service.BootReceiver" android:exported="false">
    <intent-filter>
      <action android:name="android.intent.action.BOOT_COMPLETED"/>
      <action android:name="android.intent.action.MY_PACKAGE_REPLACED"/>
    </intent-filter>
  </receiver>
  <activity android:name=".share.ShareActivity"> <!-- SEND / SEND_MULTIPLE text/*, image/*, video/*, */* --> </activity>
  <!-- MainActivity: VIEW for https://wa.me/*, https://chat.whatsapp.com/*, whatsapp://send -->
</application>
```

- Runtime permissions are requested **just in time**: notifications at onboarding; mic on first voice note or call; camera on first video call or before the first camera capture (§7.4); location on first location send; Bluetooth on call start when a headset is present.
- No `READ_CONTACTS` and no storage permissions: the Photo Picker, SAF and MediaStore inserts need none.

### 7.2 Connection foreground service (F-NOT-1/2, NFR-5/6)

As built in change 006 ([spec](docs/changes/006-connection-service/spec.md)):

- `startForeground` with `ServiceCompat.startForeground(..., FOREGROUND_SERVICE_TYPE_REMOTE_MESSAGING)` on API 34+; untyped on 31–33. A refused foreground start is logged and the service stops; nothing crashes.
- Notification channel `connection` at IMPORTANCE_MIN (Android shows a foreground service's notification at low at least), silent, with no badge. Its **title** is the state, first match wins: "Can't connect. Tap to open" (`CoreState.Failed` or link `Failed`), "Logged out", "Connected", "Waiting for network" (no usable network), "Not linked", else "Connecting…". Tapping it opens the app. Small icon: Material Symbols `bolt`, filled.
- `START_STICKY`. `BootReceiver` starts the service on `BOOT_COMPLETED` (after the first unlock; the receiver is not direct-boot aware) and `MY_PACKAGE_REPLACED`, only when linked (allowed for `remoteMessaging` from `BOOT_COMPLETED`).
- A **usable network** is the default network with internet, validated by Android, and not blocked for the app. `NetworkMonitor` (`registerDefaultNetworkCallback`) starts from the network present at registration, which asks for nothing; then one `Reconnect` when a usable network appears after none or a different network becomes the usable default; none for changes on the same network. Sent only while the link is `Connecting`, `Connected`, `Disconnected` or `Unlinked`: never in `Starting`, `Failed` (which includes a temporary ban and an outdated client) or `LoggedOut`. Losing the network only changes the title; the core keeps its own retries.
- Doze: with the battery exemption (onboarding, item 6), the WebSocket keepalive (whatsapp-rust) keeps the connection. On Android the core's `link_watch` does not treat a gap between its clocks as a sleep (fork change, change 006): otherwise it would reconnect after nearly every CPU suspend. **[VERIFY@M4]** a 24 h idle soak on both devices for NFR-5. If the soak shows the link down for more than the watchdog's 2 minutes while a network is available, add an `AlarmManager.setExactAndAllowWhileIdle` heartbeat that nudges `Reconnect` only in that case.
- Watchdog: when the link stays `Connecting`/`Disconnected` for 2 minutes with a usable network (awake time), force `Reconnect`; again at 4 and 6 minutes. If not `Connected` 2 minutes after the third, post "ZapFast can't reach WhatsApp" / "Messages may be delayed. Tap to open." on channel `errors` (default importance, alerts once) and force nothing more until `Connected` or a network change. The notification clears itself on `Connected`.
- The service never holds a permanent wake lock. Short partial wake locks (≤ 10 s) cover processing incoming messages and posting notifications (item 16).

### 7.3 Notifications (F-NOT-3..10)

- Channels (created at startup, IDs stable): `messages`, `groups`, `calls_incoming` (IMPORTANCE_HIGH, ringtone, full-screen), `calls_missed`, `connection`, `transfers`, `errors`. Per-conversation channels are created via `setConversationId` when the user customizes a chat.
- `MessagingStyle` with `Person` objects (avatar `IconCompat` from the avatar file), `setGroupConversation(true)` for groups, the last 8 messages per chat, an image preview for photos (a content URI through `FileProvider`, read-only grant).
- Actions: **Reply** (`RemoteInput`, processed by `NotificationActionReceiver`, which calls `SendText` and appends the reply to the style), **Mark as read** (`MarkRead`). Both work from the device lock screen; when ZapFast's app lock is on, Reply requires unlocking (`setAuthenticationRequired(true)` on API 31+).
- `ShortcutManagerCompat.pushDynamicShortcut` for each notified chat (long-lived, with `LocusId`), so the notification becomes a conversation, plus Direct Share targets. Shortcuts are never pushed for locked chats.
- Withdrawal: on `Read` events for a chat (here or on the phone), cancel that chat's notification and update the summary.
- Locked chats and app-lock privacy: the content becomes "New message", the sender is hidden, and `VISIBILITY_PRIVATE` with a public version is used.
- Deduplication: notify only for `Incoming` events with `live == true` (not history sync), not from self, chat not muted, and chat not currently visible (tracked by `ForegroundChatTracker`).

### 7.4 Media pipeline (F-MED-*)

- **Download:** the UI asks `Download { manual, chat, message }` → `DownloadProgress` → `Downloaded { path }` (decrypted file in the core's media cache). `MediaRepository` maps the message ID to a local path and state.
- **Auto-download:** Kotlin decides from DataStore policy plus `NetworkCapabilities` (metered or not) and issues `Download { manual: false }` for visible or near-visible items. The core's 64 MiB auto-download cap stays authoritative.
- **Images:** Coil 3 loads from file paths through a custom `Keyer`. Memory cache is 25% of the app heap; the disk cache stays disabled for originals (they're already files), and thumbnails are generated and cached by Coil. Inline sizes are bounded to the bubble size.
- **Video:** a pool of at most 2 `ExoPlayer` instances, attached to the visible cell. Full screen uses a dedicated player with PiP (`setAutoEnterEnabled(true)` on API 31+).
- **Send:** Photo Picker or SAF URIs → `ContentResolver` copy to `filesDir/zapfast/outgoing/<uuid>.<ext>` (stream copy with progress; not `cacheDir`, which the OS may evict while a send is pending) → `SendFiles { paths, documents, view_once, caption }`. Files are deleted after `UploadEnded`; orphans are deleted at start.
- **Camera capture:** system intent `ACTION_IMAGE_CAPTURE`/`ACTION_VIDEO_CAPTURE` with a `FileProvider` output URI. The camera permission is requested before launching the intent (declaring `CAMERA` makes the intent fail until it is granted).
- **Save to device:** `MediaStore` insert into `Pictures/ZapFast`, `Movies/ZapFast` or `Download/ZapFast` (no permission needed on API 29+).
- **Open document:** `FileProvider` URI + `ACTION_VIEW` with a read grant.

### 7.5 Voice messages (F-VOI-*)

- **Record:** `AudioRecord(MIC, 48000, MONO, ENCODING_PCM_FLOAT)` on a dedicated thread, streaming to a WAV file in `filesDir/voice/outgoing/<draft>/`. A live amplitude (RMS per 50 ms) feeds the waveform UI. The 15-minute cap matches WhatsApp. Preview (F-VOI-2) plays the file through Media3. On send → `ZapCore.send_voice_file(caller, chat, path, quote_id)`; the file survives a process kill and is deleted once sent or deleted.
- Cancel and lock gestures are implemented with `pointerInput` drag tracking, thresholds at 30% width (cancel) and 80 dp up (lock), with haptics at each threshold.
- **Play:** Media3 with a `PlaybackParameters` speed of 1/1.5/2. The waveform comes with the message; one sent without it shows even bars (spec 029). The scrubber is the custom `WaveformSeekBar` (§8.6).
- **Earpiece:** `SensorManager` `TYPE_PROXIMITY` plus `PowerManager.PROXIMITY_SCREEN_OFF_WAKE_LOCK`. Audio attributes switch to `USAGE_VOICE_COMMUNICATION` and route to the earpiece via `AudioManager.setCommunicationDevice` while near.
- **Audio focus:** `AUDIOFOCUS_GAIN_TRANSIENT` for playback and recording (F-VOI-7).

### 7.6 Stickers, GIFs, emoji

- Animated WebP: Coil `AnimatedImageDecoder.Factory()`. Lottie: the core supplies a sticker file. If it's a gzip-compressed Lottie JSON (`.was`/`.tgs`-like), decompress to JSON in cache and render with `LottieAnimation` **[VERIFY@M5]**. Fallback: the core's `rasterlottie` renders frames to an animated WebP in cache.
- Emoji: system emoji with `EmojiCompat` (bundled or downloadable fonts not required on API 31+). The picker is `androidx.emoji2.emojipicker.EmojiPickerView` hosted in Compose via `AndroidView`, with themed colors.
- GIF search: core `SearchGifs` → `Gifs` (URLs/previews) → MP4 previews in a staggered grid; a pooled `ExoPlayer` plays only the visible items, streaming through the proxy set in F-SET-8 (PRD principle 2).

### 7.7 Share target and deep links (F-SYS-2/3)

- `ShareActivity` (translucent, `singleTask`): it parses `EXTRA_TEXT`/`EXTRA_STREAM`, shows the chat picker (bottom sheet, multi-select), an optional caption, then copies the streams (§7.4) and sends to each chosen chat. Direct Share targets come from the shortcuts (§7.3).
- `wa.me/<num>?text=` → `EnsureChat` + composer prefilled (not auto-sent). `chat.whatsapp.com/<code>` → invite preview sheet (F-GRP-5).

### 7.8 App lock and locked chats (F-SEC-2/3/7)

- `AppLockManager` (singleton): `locked: StateFlow<Boolean>`. It locks on `ProcessLifecycleOwner` `ON_STOP` + timeout, and unlocks via `BiometricPrompt` with `BIOMETRIC_STRONG or DEVICE_CREDENTIAL`.
- When locked, `MainActivity` overlays the `LockScreen` route above the nav host. While app lock is enabled, `setRecentsScreenshotEnabled(false)` (API 33+) hides content in Recents (PRD F-SEC-2). `FLAG_SECURE` is set only on the PRD F-SEC-7 screens (view-once, the app-lock screen, the Locked folder, locked conversations; a locked conversation includes its contact or group info and everything opened from it, such as the viewer, media and docs, its starred messages, and their sheets, menus and dialogs). On API 31–32, which have no Recents switch, `FLAG_SECURE` applies app-wide while app lock is enabled.
- Locked chats: the core `SetLocked` flag hides them from the main list (core-side filtering + UI). The Locked folder needs a fresh biometric auth valid for 30 s per entry. Locked conversations set `FLAG_SECURE`. Search and the share picker always leave locked chats out, even while the folder is open (change 038). `SetLocked` also removes the chat's dynamic and long-lived shortcuts (PRD F-SEC-3).
- There's no app-specific PIN in v1; the device credential is the fallback (fewer settings).

### 7.9 Chat export (F-EXP-*)

- `ExportChat { chat, target: Text | Zip }` → the core writes to `cacheDir/export/<name>.{txt,zip}` with `ChatExportProgress` → `ChatExportFinished(path)`.
- Kotlin then offers **Save** (SAF `CreateDocument`, stream copy) or **Share** (`FileProvider` + `ACTION_SEND`). The cache file is deleted after 1 h or on next start.
- **[VERIFY@M7]** that `ChatExportTarget` supports a path-based target without `rfd`; adapt it in the patch set if it only supports dialog picking.

### 7.10 Calls (F-CAL-*)

**Signaling and state:** core `StartCall`/`AnswerCall`/`DeclineCall`/`HangupCall` and `Event::Call(CallUpdate)` drive a Kotlin `CallStateMachine` (Idle → Outgoing/Incoming → Connecting → Active → Ended). It also handles `PhoneOnlyCall` (answered on the phone).

**Telecom (core-telecom):**

- `CallsManager.registerAppWithTelecom(CAPABILITY_BASELINE or CAPABILITY_SUPPORTS_VIDEO_CALLING)`.
- Outgoing: `addCall(CallAttributesCompat(DIRECTION_OUTGOING, CALL_TYPE_VIDEO/AUDIO))`, then start the core call.
- Incoming: `Event::Call(Incoming)` → `CallService` (FGS `phoneCall`) posts a `NotificationCompat.CallStyle.forIncomingCall` notification with a full-screen intent to `IncomingCallActivity` (show-when-locked, turn-screen-on), then calls `addCall(DIRECTION_INCOMING)`. Telecom callbacks (`onAnswer`, `onDisconnect`, `onSetActive`, `onSetInactive`) map to core commands. `CallService` runs with type `phoneCall` while ringing and adds `microphone` (and `camera` for video) after the user answers **[VERIFY@M6]**. Onboarding checks `canUseFullScreenIntent()`; if it is denied, the §14 user-actionable card links to the setting.
- Audio endpoints: `CallControlScope.availableEndpoints`/`requestEndpointChange` drive the route picker (earpiece, speaker, Bluetooth, wired).

**Audio (T-11):**

- `CallAudioEngine` (Kotlin; separate capture and playback threads, each with `THREAD_PRIORITY_URGENT_AUDIO`):
  - Capture: `AudioRecord(VOICE_COMMUNICATION, 16000, MONO, PCM_16BIT)`, reading 960-sample frames into `ZapCore.call_push_mic(frame)`. Attach `AcousticEchoCanceler`/`NoiseSuppressor`/`AutomaticGainControl` when available.
  - Playback: `AudioTrack` (usage `VOICE_COMMUNICATION`, content `SPEECH`, 16 kHz mono PCM_16BIT, low-latency performance mode). Each 60 ms it writes `ZapCore.call_pull_speaker()`.
- Core side: the `CallAudioIo` Android impl bridges the engine's stable channels to `rtrb` rings. The core's sonora AEC is **disabled by default** on Android when the platform AEC is present, and enabled automatically if `AcousticEchoCanceler.isAvailable()` is false **[VERIFY@M6: echo matrix on both devices]**.
- `AudioManager.mode = MODE_IN_COMMUNICATION` during the call, restored afterwards.

**Video (T-12):**

- Local: CameraX `ImageAnalysis` (target 640×480, `STRATEGY_KEEP_ONLY_LATEST`, `OUTPUT_IMAGE_FORMAT_YUV_420_888`). Convert to packed I420 (respecting row and pixel strides) and call `ZapCore.call_push_camera(FfiI420Frame { width, height, rotation, y, u, v })`. The preview uses CameraX `Preview` in a separate surface (no round trip).
- Remote: the core decodes with openh264 → `VideoTick` → `zapfast-ffi` writes the latest frame into a triple buffer → Kotlin polls at most 30 fps via `call_latest_remote_frame()` (returns `FfiI420Frame?`) → a GL ES 3 renderer (YUV→RGB shader) in `AndroidExternalSurface`.
- Encoding targets: 480p at 15–24 fps, adaptive per the core's bitrate. Thermal: listen to `PowerManager.addThermalStatusListener` and drop to 360p/12 fps at `THERMAL_STATUS_MODERATE` or worse.
- PiP: `MainActivity` with `setAutoEnterEnabled(true)` and PiP actions (mute, hang up) via `RemoteAction`.

**Proximity:** a `PROXIMITY_SCREEN_OFF_WAKE_LOCK` during voice calls on the earpiece route.

### 7.11 Location (F-CMP-13, F-CNV-15)

- Send: `LocationManager.getCurrentLocation(FUSED_PROVIDER or GPS_PROVIDER)` (no Google Play Services dependency) → a confirmation sheet showing ZapFast's drawn map card and the reading's accuracy, with no place-name lookup → `SendLocation` (change 035).
- Map preview: the sender's map picture that a received location carries; otherwise ZapFast's own map card, drawn in Compose from the theme (DESIGN SendLocation), with nothing fetched (owner, 2026-12-22, change 035; replaces the OpenStreetMap tile decided 2026-11-29). Tapping opens a `geo:lat,lng?q=lat,lng(label)` intent.

### 7.12 Contacts and avatars

- The core provides contacts and names. Avatars: `FetchAvatar` → `Avatar` event (image) → `zapfast-ffi` writes `cache/avatars/<jid>-<id>.png` → Coil loads the file; fallback initials on a tonal circle.
- Hero-shape avatars use `Modifier.clip(MaterialShapes.Cookie9Sided.toShape())` (or similar), chosen deterministically per chat (§8.4).

## 8. Design-system implementation (M3 Expressive)

All M3E code lives in `core:designsystem`. Features never call experimental M3E APIs directly; they use the wrappers below (R-7).

### 8.1 Theme

```kotlin
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun ZapTheme(prefs: ThemePrefs, content: @Composable () -> Unit) {
    val dark = when (prefs.mode) { System -> isSystemInDarkTheme(); Light -> false; Dark -> true }
    val accent = phoneAccent(LocalContext.current)     // system_accent1_500; null: seed #00A884
    val contrast = rememberPhoneContrast()             // 0 to 1; 0 before API 34 and when lowered
    val schemes = zapScheme(prefs, dark, accent, contrast)   // vivid; the same at contrast 0; the dark one
    MaterialExpressiveTheme(
        colorScheme = schemes.scheme,
        typography = ZapTypography,          // Roboto Flex + emphasized styles
        shapes = ZapShapes,
        motionScheme = if (LocalReduceMotion.current) MotionScheme.standard() else MotionScheme.expressive(),
    ) { CompositionLocalProvider(LocalZapExtras provides ZapExtras(scheme, dark)) { content() } }
}
```

- `zapScheme` (change 024) builds Material's 2021 Vibrant scheme itself, with AMOLED applied. `OwnBubbleColors` draws outgoing bubbles in the scheme at contrast 0, `OnBlackColors` what lies on black in the dark one; `contrastBorder()` gives floating surfaces their line at raised contrast (DESIGN.md §3.5).
- `toAmoled()`: `background = surface = surfaceContainerLowest = Black`, with `surfaceContainerLow/…/Highest` darkened to the values in DESIGN.md §3 (DESIGN.md owns every colour value).
- Edge-to-edge: `enableEdgeToEdge()` with system bar contrast enforcement off; every screen handles `WindowInsets` explicitly.
- `LocalReduceMotion`: read from `Settings.Global.ANIMATOR_DURATION_SCALE == 0f`.

### 8.2 Typography (Roboto Flex)

- `res/font/roboto_flex.ttf` (variable). Families are built with `Font(R.font.roboto_flex, variationSettings = FontVariation.Settings(FontVariation.weight(w), FontVariation.width(wd), FontVariation.Setting("opsz", size)))`.
- `ZapTypography` = M3 baseline sizes with Roboto Flex, plus emphasized variants (higher weight). Custom styles such as `ZapType.screenTitle` (collapses into `titleLarge` on scroll) and `ZapType.pairingCode` (tabular figures, `fontFeatureSettings = "tnum"`) take their size, weight, width axis and spacing from DESIGN.md §4.

### 8.3 Shapes

- `ZapShapes`: M3E corner scale (extraSmall 4, small 8, medium 12, large 16, largeIncreased 20, extraLarge 28, extraLargeIncreased 32, extraExtraLarge 48, full).
- `BubbleShape(position: Single|First|Middle|Last, outgoing)`: a `RoundedCornerShape` with 20/6 dp corner rules (PRD §10.4).
- Morphs use `androidx.graphics.shapes` `Morph(start, end)` driven by an `animateFloatAsState` spring from `MotionScheme`, via a `MorphShape(progress)` `Shape` implementation.

### 8.4 Hero shapes

- `HeroShapes` is the list of six `MaterialShapes` in DESIGN.md §5.3, in that order **[VERIFY@M1: exact names in material3 1.5.0]**.
- `heroShapeFor(chatId) = HeroShapes[Math.floorMod(chatId.hashCode(), size)]`. Press morphs to `Circle`; in a call the shape scales 1.0–1.06 with the remote audio RMS (smoothed with a spring).

### 8.5 Component map (M3E API → ZapFast usage)

| M3E component | Status in 1.5.0 | ZapFast usage |
|---|---|---|
| `MaterialExpressiveTheme`, `MotionScheme.expressive()` | Stable | Root theme |
| `LargeFlexibleTopAppBar` / `MediumFlexibleTopAppBar` + `TopAppBarScrollBehavior` | Stable | Top-level titles, chat info |
| `ShortNavigationBar` (wrapped in a floating container) | Stable **[VERIFY@M1]** | Floating bottom nav |
| `SearchBar` (slot-based) + `SearchBarState` | Stable | Chats search |
| `ButtonGroup`, `ToggleButton`, connected button groups | Stable | Filters, call controls, link tabs |
| `FloatingActionButtonMenu` | **[VERIFY@M1]** | Chats FAB menu |
| `HorizontalFloatingToolbar` | Stable | Selection actions, media viewer |
| `LoadingIndicator`, `ContainedLoadingIndicator` | Experimental | Sync, link, pull-to-refresh |
| `WavyCircularProgressIndicator`, `WavyLinearProgressIndicator` | Stable | Upload/download, export |
| `MaterialShapes`, `toShape` | Experimental | Hero avatars, illustrations |
| Expressive `ListItem` (segmented) | Stable | Settings, chat info sections (not the chat list, per D-20) |
| Expressive `TextField` (`roundedShape`) | Stable | Composer field base, forms |
| `ModalBottomSheet` | Stable | Attach sheet, pickers |
| `Slider` (stateful `SliderState`) | Stable | Base for `WaveformSeekBar` track customization |

### 8.6 Custom components (in `core:designsystem`)

| Component | Spec |
|---|---|
| `MessageBubble` | Slot API (content, quote, reactions, meta). `BubbleShape`; color by direction. Max width per DESIGN.md §6. Long-press and swipe-to-reply via `anchoredDraggable` with resistance and a haptic at 64 dp |
| `ComposerPill` | A `Surface(shape = full)` floating with the insets in DESIGN.md §6; `BasicTextField` inside; leading emoji toggle, trailing attach and camera; `imePadding()` |
| `MorphingActionButton` | 56 dp; `MorphShape(Cookie4Sided ↔ RoundedSquare)`; icon crossfade mic↔send; `HapticFeedback CONFIRM` |
| `WaveformSeekBar` | Canvas bars (core waveform, normalized to 28 bars, DESIGN §8); played portion in `primary`, rest in `onSurfaceVariant` at 38%; drag to seek with SEGMENT_TICK haptics; a wavy-line style in the in-call/mini-player context to echo the reference |
| `ReactionPill` | Overlaps the bubble's bottom edge; pop-in spring; counts |
| `DoodleBackground` | Pre-rendered tile (`ImageBitmap` 512×512) from vector sources in `assets-src/`, tinted with `ColorFilter.tint(onSurface.copy(alpha = …))` at the alpha in DESIGN.md §3.4; drawn with `drawWithCache` as a repeated `ImageShader`; parallax offset tied to the list scroll |
| `ShapeAvatar` | A circle in lists; hero `MaterialShape` in headers; initials fallback |
| `ConnectionBanner` | Animated slide under the app bar, with `ContainedLoadingIndicator` |
| `ZapNavBar` | Floating container (28 dp radius, 12 dp margins, `surfaceContainer`, tonal elevation 3) holding `ShortNavigationBar`; hides on scroll via `NestedScrollConnection` |
| `FloatingOngoingCard` | The active call or voice-note mini player above the nav bar (like the reference's mini player) |

### 8.7 Motion and haptics implementation

- Use `MaterialTheme.motionScheme.defaultSpatialSpec()`/`fastSpatialSpec()`/`defaultEffectsSpec()` everywhere. No hard-coded `tween` except for reduced-motion fallbacks.
- Shared elements: `SharedTransitionLayout` at the `NavDisplay` level, with `Modifier.sharedElement(rememberSharedContentState("avatar-$chatId"))` and `"media-$messageId"`.
- `ZapHaptics` wrapper over `View.performHapticFeedback` with the constants and rules in DESIGN.md §7. No-op when the system haptics setting is off.

### 8.8 Screenshot baselines

Roborazzi golden images for each `XxxScreen` in light and dark at font scale 1.0, and dark at 2.0; AMOLED for the four top-level tabs and the conversation only (owner, 2026-12-24, change 045). They're stored in `android/**/src/test/snapshots` and reviewed in PRs (D-26).

## 9. Build system and developer environment (Windows + WSL2)

### 9.1 One-time setup (Windows dev machine)

1. **Android Studio** (latest stable) with Android SDK Platform 37, Build-Tools, Platform-Tools, an emulator image (x86_64, API 35+, Google APIs), and a physical device with USB debugging.
2. **WSL2** with **Ubuntu 24.04**: `wsl --install -d Ubuntu-24.04`.
3. Inside WSL:
   ```bash
   sudo apt install -y build-essential clang perl make pkg-config unzip git python3 cmake
   # For Linux builds of the core (its tests; the desktop build): cpal's ALSA and PipeWire backends.
   sudo apt install -y libclang-dev libasound2-dev libpipewire-0.3-dev
   curl https://sh.rustup.rs -sSf | sh -s -- -y --default-toolchain 1.98.0
   rustup target add aarch64-linux-android x86_64-linux-android
   cargo install cargo-ndk
   # Android NDK (Linux build): download the pinned NDK zip from developer.android.com and unzip it
   # into ~/Android/Sdk/ndk/<pinned version> (sdkmanager would need a JDK inside WSL).
   # Pin the exact NDK version in scripts/build-core.sh.
   export ANDROID_NDK_HOME=~/Android/Sdk/ndk/<pinned version>
   ```
4. Clone the repo **on the Windows filesystem**, in any folder, for Android Studio performance, with submodules (`git clone --recurse-submodules`).
5. Rust builds run in WSL with `CARGO_TARGET_DIR=~/.cache/zapfast-target`, on the Linux filesystem for speed. The sources are read from the checkout through `/mnt/<drive>/…`; the wrapper finds the path itself with `wslpath`.
6. The repository's `.gitattributes` sets `*.sh text eol=lf`, so the shell scripts run in WSL from a Windows checkout.

### 9.2 Build commands

| Task | Command (Windows PowerShell) |
|---|---|
| Build the core (arm64) and regenerate bindings | `.\scripts\wsl-build-core.ps1` (→ `wsl.exe -e bash -lc "cd $(wslpath '<checkout>') && scripts/build-core.sh"`, where the wrapper fills in its own repository folder) |
| Build the core incl. x86_64 for the emulator | `.\scripts\wsl-build-core.ps1 -WithX86` |
| Debug APK | `.\gradlew :app:assembleDebug` (or Run in Android Studio) |
| Unit and screenshot tests | `.\gradlew testDebugUnitTest verifyRoborazziDebug` |
| Instrumented tests | `.\gradlew connectedDebugAndroidTest` |
| Rust tests (WSL) | `cargo test -p zapfast-ffi && (cd core/zapfast && cargo test --no-default-features --features core)` (the second half from item 3; until then the fork's CI runs it) |
| Check the core builds for Android (both ABIs) | `.\scripts\wsl-build-core.ps1 -CheckCore -WithX86` (`scripts/check-core.sh`, change 003) |

- A Gradle task `buildRustCore` (in the `build-logic` rust convention plugin) runs the PowerShell wrapper on Windows or the shell script on Linux. It's wired as `preBuild` **only** when `rust/**` or `core/zapfast/**` changed since the last build (input hashing), so Kotlin-only iterations never touch Rust.

### 9.3 Build variants

| Variant | ABIs | Minify | Signing | Use |
|---|---|---|---|---|
| `debug` | arm64-v8a, x86_64 | No | Debug key | Daily development, emulator |
| `benchmark` | arm64-v8a | Yes (R8) | Debug key | Macrobenchmark, Baseline Profile generation |
| `release` | arm64-v8a | R8 full mode, resource shrinking | Release keystore (CI secret) | GitHub Releases |

- R8 keep rules: UniFFI/JNA classes (`-keep class com.sun.jna.** { *; }`, `-keep class uniffi.** { *; }`, and the generated package).
- The UniFFI Kotlin bindings use **JNA**: the `net.java.dev.jna:jna:<ver>@aar` dependency.
- Versioning: `versionName = "MAJOR.MINOR.PATCH"` from the git tag; `versionCode = MAJOR*10000 + MINOR*100 + PATCH`. `BuildConfig.CORE_COMMIT` is the submodule SHA.

## 10. Testing strategy (D-26: thorough)

| Layer | Tooling | Scope | Runs in |
|---|---|---|---|
| Rust core (upstream tests) | `cargo test --no-default-features --features core` | Upstream test suite under the core feature | CI (Linux), WSL |
| Rust FFI | `cargo test -p zapfast-ffi` | Command/Event mapping exhaustiveness, correlation and timeout logic, audio ring buffers, I420 conversions, key store contract | CI, WSL |
| Kotlin unit | JUnit4, coroutines-test, Turbine, MockK | Repositories (event reduction, paging), ViewModels (state transitions), markup parser, notification policy, AppLockManager, CallStateMachine | CI (JVM) |
| Screenshot | Roborazzi + Robolectric | Every `XxxScreen` × {light, dark, AMOLED} × {1.0, 2.0 font} + key components | CI (JVM) |
| Instrumented UI | Compose UI test, Espresso, UIAutomator | Onboarding flow, send/receive with `FakeCoreBridge`, notifications (UIAutomator), share target, predictive back, app lock | CI emulator (x86_64, API 35) via `reactivecircus/android-emulator-runner` |
| Real-core smoke | Instrumented test | Load the real `.so`, start with a test `SecretStore` in a temp folder and no network, receive `Link`, shut down | CI emulator (x86_64) |
| Integration (manual + scripted) | Real account on the reference devices | Link, history sync, media, calls, background soak; NFR-7 check: kill during send, airplane mode, reboot | Developer, before each milestone exit |
| Performance | Macrobenchmark | Startup, chat-list scroll, open chat, conversation scroll (NFR-1/2/3) | Physical device, before releases |

- **`FakeCoreBridge`** (`core:testing`): implements the same interface as `CoreBridge`, backed by scripted fixtures (chats, messages, media files in test assets) and emitting realistic event sequences. All UI tests use it; no real WhatsApp traffic ever runs in CI.
- The `CoreBridge` interface is extracted so that Hilt test modules swap in the fake.
- Coverage target: ≥ 70% line coverage for `core:data` and ViewModels (Kover), with no target for UI code (screenshot tests cover it instead).

## 11. CI/CD and release

### 11.1 `ci.yml` (push and PR)

1. **rust** (ubuntu-latest): checkout with submodules → rust-toolchain 1.98.0 + targets → `Swatinem/rust-cache` → `cargo fmt --check`, `cargo clippy -D warnings` (ffi crate), `cargo test -p zapfast-ffi` and `cargo test --no-default-features --features core` (core) → NDK setup (pinned) → `scripts/build-core.sh --with-x86` → upload artifact `core-artifacts` (`.so` files and bindings, used by the jobs below).
2. **android** (needs rust): download `core-artifacts` → JDK 21 → Gradle cache → `spotlessCheck detekt lint` → `testDebugUnitTest verifyRoborazziDebug koverVerify` → `assembleDebug`.
3. **changes**: decides whether the emulator runs: on a pull request, only when it touches `rust/`, `core/`, `scripts/`, `.gitmodules`, the workflows, `android/gradle/`, `android/build-logic/`, `android/core/bridge/`, `android/app/`, `android/service/`, `android/core/data/`, `android/core/model/` or `android/core/testing/`; on every push to `main`.
4. **instrumented** (needs rust and changes, 45-minute limit): KVM-enabled ubuntu runner → download `core-artifacts` → `android-emulator-runner` (API 35, x86_64, google_apis) → airplane mode, Wi-Fi and data off → `--continue :core:bridge:connectedDebugAndroidTest :service:connectedDebugAndroidTest`, then a check that no result file holds a `<failure` (a crashed run can leave Gradle successful; change 006). No WhatsApp traffic: every instrumented test that starts the real core first checks there is no active network (`assertOffline`, §10).
5. **release build** (item 8): build the signed arm64 release APK with a single-use key, report its size against NFR-8's 45 MB in the run summary (report only, owner 2026-12-06), and run the start-up check.

### 11.2 `release.yml` (tag `v*`)

1. Take the core from the passing CI run of the tagged commit on `main` (arm64) → `assembleRelease` with R8.
2. Sign with the keystore from the `release` Environment's secrets (tags `v*` only, the owner's approval before each run; `ZAPFAST_KEYSTORE_B64`, `ZAPFAST_KEYSTORE_PASSWORD`, `ZAPFAST_KEY_ALIAS`, `ZAPFAST_KEY_PASSWORD`) using `apksigner` (v2+v3 signatures).
3. Generate `SHA256SUMS`, then create the GitHub Release (pre-release for `v0.*`), attaching `zapfast-<version>-arm64-v8a.apk`, the checksums and `zapfast-<version>-mapping.txt` (as a release asset for de-obfuscation).
4. **Obtainium** on the phones tracks `Mrunal-Shah7/whatsapp-expressive` releases (the repository is public: Obtainium needs no token), with the APK filter regex `arm64-v8a\.apk$`.

### 11.3 Signing key custody

- Generate the release keystore once (RSA 4096, 30-year validity) and store it offline in two places (password manager + an encrypted USB). Losing it means uninstalling and reinstalling, which means relinking and losing the local archive.

## 12. Security and privacy implementation

### 12.1 Data at rest

| Data | Location | Protection |
|---|---|---|
| Archive (`archive.db`) | `filesDir/zapfast/state/accounts/<id>/` (the core's state folder; the first account is `1`) | SQLCipher, 256-bit key (§12.2) |
| Session/device store (`session.db`, Signal keys) | same | App sandbox + file-based encryption (FBE, credential-encrypted storage): accepted risk (PRD F-SEC-1). **[VERIFY@M1]** whether upstream encrypts it |
| Media cache | `filesDir/zapfast/.../media` (not `cacheDir`, so the OS doesn't evict media mid-session); size-managed by the core. As built (change 004), `CoreConfig.cache_dir` is `cacheDir/zapfast`, and the core keeps media, avatars and stickers under its cache root (`core/zapfast/src/paths.rs`): the item that brings media decides which one changes | App sandbox + FBE |
| App preferences | DataStore in `filesDir/datastore` | App sandbox; contains no secrets |
| Wrapped archive key | `noBackupFilesDir/keys/<service>-<user>.enc` (characters outside `[A-Za-z0-9._-]` replaced; 12-byte IV, then the ciphertext) | AES-256-GCM, key in Android Keystore |

- `allowBackup=false`, and `data_extraction_rules.xml` excludes all domains for both cloud backup and device transfer.
- The core's files are created with 0600/0700 permissions (upstream `ensure()` already does this).

### 12.2 Keystore-backed `SecretStore`

- On first start, Kotlin creates the Keystore key `zapfast_archive_wrap`: AES/GCM/NoPadding, 256-bit, TEE-backed (not StrongBox; see T-15), `setUserAuthenticationRequired(false)` (the service must start after boot without the user present), `setUnlockedDeviceRequired(false)`.
- The `SecretStore.get/set/delete` callbacks are implemented by `KeystoreSecretStore`, which encrypts and decrypts blobs into `noBackupFilesDir/keys/<service>-<user>.enc`.
- `zapfast-ffi` installs a `keyring_core` credential store that delegates to `SecretStore`, so `archive/encryption.rs::key_for()` works unchanged (32-byte key, `Zeroizing`).
- If the Keystore key is invalidated (for example, the device is reset), the archive can't open. Show the "Archive key lost" screen: relink and start a fresh archive (the core's `StartOverArchive`).

### 12.3 Runtime protections

- `FLAG_SECURE` per PRD F-SEC-7. App lock per §7.8.
- Exported components: only `MainActivity` (launcher, VIEW links) and `ShareActivity` (SEND). Everything else has `exported=false`. The `NotificationActionReceiver` uses explicit `PendingIntent`s with `FLAG_IMMUTABLE` (mutable only for the RemoteInput reply, which is explicit).
- `FileProvider` paths are limited to `media/`, `outgoing/` and `export/` subtrees. Grants are read-only and temporary.
- Network: all traffic goes through the core (rustls). Kotlin makes only one kind of network call, through the proxy set in F-SET-8: streamed GIF previews (§7.6). Location previews fetch nothing (§7.11). Coil loads local files only. The network security config sets `cleartextTrafficPermitted=false`.
- Intent input from links and shares is validated (phone-number regex, invite-code charset) before reaching the core.

### 12.4 Log redaction

- Rust uses `android_logger` (tag `zapfast`). As built in change 004: a line whose target or module is one of the core's protocol targets (`zapfast::diagnostics::is_protocol_target`) is replaced by the core's own summary (`protocol_summary`), or by "protocol diagnostic (private details omitted)"; the filter is `warn,zapfast=info,zapfast_ffi=info,Client=info` in release and `info` plus `debug` for the core, the bridge and `whatsapp_rust`/`wacore` in debug builds. A hands-on run found no number, pairing code or QR payload in the device log (change 004, AC-9). Release builds default to Info, with no message bodies, numbers, JIDs, keys or QR/pairing payloads, mirroring the upstream "never log" rules (PRD F-SEC-8).
- Kotlin uses a `ZapLog` wrapper: `BuildConfig.DEBUG`-gated verbose logging and a release ring buffer (last 5,000 lines) written to `filesDir/logs/` for diagnostics export (F-SET-10). A unit test runs a redaction regex suite (phone numbers, JIDs, base64 blobs) over sample logs.

## 13. Performance engineering

- **Baseline Profile:** generated by the `benchmark` module's `BaselineProfileRule` covering startup → chat list scroll → open chat → scroll messages → open media. It ships with `profileinstaller`.
- **Startup path:** `Application.onCreate` does nothing heavy (Hilt graph lazy; core start happens in the service). `MainActivity` shows the chat list from the core's first `Chats` event. The core loads the chat list from the archive immediately on start, before connecting **[VERIFY@M1]**. The splash screen API keeps the splash until the first chats are rendered or 800 ms pass. **[VERIFY@M1]** the SQLCipher key is passed as a raw key, so no KDF runs at open.
- **Compose:** stable/immutable UI models; `LazyColumn` keys and contentTypes; `derivedStateOf` for scroll-dependent UI; avoid recomposition from the doodle parallax (`graphicsLayer` translation only); text layout precomputed off the main thread via `TextMeasurer` caching for long messages.
- **FFI cost:** avoid per-message JNI calls in loops, and decode avatars to files once.
- **Memory:** a Coil memory cache cap; at most 2 ExoPlayer instances for inline cells, plus one full-screen player; conversation window ≤ 2,000 items; `onTrimMemory` clears image caches and asks the core to trim.
- **Battery:** no Kotlin polling except the call video poller (30 fps only while visible). The connection is held by the core's single WebSocket; no wake-lock leaks (StrictMode in debug, plus a `dumpsys` check in the soak).

## 14. Logging, diagnostics and error handling

- **Error taxonomy (UI):** transient (network, timeouts) → inline retry or snackbar; user-actionable (permission denied, battery restriction) → a card with a fix action; fatal core start failure → a full-screen error with "Export logs" and "Restart core"; account logged out → relink flow (F-ONB-8).
- **Send failures:** `SendRefused`/`Error` events mark the bubble as failed with a retry; the core's own retry queue stays authoritative, and Kotlin never re-sends on its own. **[VERIFY@M2]** the core persists pending sends and resumes them after a process restart.
- **Crash handling:** a `Thread.setDefaultUncaughtExceptionHandler` writes `filesDir/logs/crash-<ts>.txt` (redacted). Rust panics abort the process (§4.3); a panic hook in `log.rs` first writes the redacted message to `filesDir/logs/`. `START_STICKY` restarts the service. A crash-loop counter in `filesDir` shows the fatal screen after two crashes within 60 s.
- **Diagnostics export (F-SET-10):** a zip of redacted Kotlin logs, the Rust log, device and app info, and core and whatsapp-rust revisions, shared via the share sheet. Never includes databases.

## 15. Technical risks and spike plan

| ID | Risk | Spike / mitigation | When |
|---|---|---|---|
| TR-1 | The `core` feature split hits unexpected desktop coupling | `cargo check --no-default-features --features core --target aarch64-linux-android`, iterating on gating until clean; record the final module list in §4.2. **Closed by change 003** (AC-2, AC-3; list in §4.2) | M0 |
| TR-2 | SQLCipher + vendored OpenSSL cross-compile | Build in WSL2 with the pinned NDK; if it fails, try `OPENSSL_DIR` with a prebuilt Android OpenSSL. **Closed by change 003** (AC-2, AC-3) | M0 |
| TR-3 | openh264 C build for Android | Build in M0; fallback: prebuilt Cisco libopenh264 for arm64, or MediaCodec encode/decode in Kotlin with H.264 Annex-B passed through the FFI. **Closed by change 003** (AC-2, AC-3) | M0 / M6 |
| TR-4 | UniFFI marshalling cost for large `Chats`/`Messages` events and call video frames | Benchmark a 2,000-chat list and a 200-message page; if > 16 ms, switch to page-on-demand calls returning compact records. At M6, measure pushing and pulling 640×480 I420 frames at 24 fps | M1 / M6 |
| TR-5 | Doze kills the WebSocket despite the exemption | 24 h soak; add the AlarmManager nudge (§7.2) | M4 |
| TR-6 | Call audio echo or latency | Device echo matrix (speaker/earpiece/BT) with platform AEC vs core AEC; pick per-device defaults | M6 |
| TR-7 | Lottie sticker compatibility | Test a sample of animated stickers; fall back to core rasterization | M5 |
| TR-8 | M3E experimental APIs change in 1.6 | Wrappers in `core:designsystem`; pin the BOM; upgrade deliberately | Ongoing |
| TR-9 | Phone 2 runs both ZapFast and the official app as companions: duplicate notifications and two apps ringing | Onboarding detects the official app (`<queries>` for `com.whatsapp`) and asks which app owns notifications and calls (PRD F-NOT-11); ZapFast stays silent for what it doesn't own | M4 |

### M0 spike definition of done

1. `core/zapfast` (fork `android-core`) builds for `aarch64-linux-android` with `--no-default-features --features core`.
2. `zapfast-ffi` builds; Kotlin bindings are generated.
3. An empty Compose app (with `ZapTheme`) loads `libzapfast_ffi.so`, starts the core with Keystore-backed secrets, and shows `LinkStatus` plus a pairing code requested from a typed phone number.
4. The CI `rust` and `android` jobs are green; the debug APK is an artifact.
5. All `[VERIFY@M0]` items are resolved and noted in the changelog.
6. The release APK size is recorded (NFR-8).

Status after change 004: 1 and 2 are met; 3 is met except `ZapTheme` (item 4), with plain Material 3; 4 is met, and the emulator job runs too (path-filtered, §11.1); 5 is met for §4.4, while the `[VERIFY@M0]` items in §5.3 and §5.4 wait for the items that use those commands; 6 waits for the release pipeline (item 8), and the debug size is recorded in change 004's `build.md`.

## 16. Change control

- Technical decisions (T-xx) change through a PR titled `TRD: …`, with a changelog line. If the change affects scope or behavior, update the PRD in the same PR.
- Every `[VERIFY@Mx]`/`[DECIDE@Mx]` tag must be resolved, and removed from the text, by the end of its milestone.

### Changelog

| Date | Version | Change |
|---|---|---|
| 2026-11-29 | 1.0 | Initial locked TRD |
| 2026-11-29 | 1.0.1 | EGM review fixes F1–F20, approved by the owner (`docs/egm/TRD/goldfish_review_report.md`): lossless event delivery; voice via WAV file; rejected options on T-02/03/10/11/12/14; §5.4 correlated requests removed; batching removed; locked-chat shortcuts; outgoing staging in `filesDir`; `panic = "abort"`; VERIFY tags for channels and unlocated commands; `floorMod`; TEE instead of StrongBox; `ndk-context` removed; call FGS types and full-screen intent; camera permission; TR-4 frame cost; separate audio threads; jump-to-message; build and test fixes; `session.db` accepted risk; wording fixes |
| 2026-11-29 | 1.0.2 | Owner's answers to the setup questions: compileSdk decided by the scaffold (T-18); fixes stay in the fork, nothing upstream (§4.2); nothing generated checked in, `useCiCore` and the bindings check removed (§5.6, §9.2, §11.1); layering rule 2 names its two exceptions (§6.2); GIF previews and OSM tiles through the proxy, [DECIDE@M5] resolved (§7.6, §7.11, §12.3); FLAG_SECURE only on PRD F-SEC-7 screens (§7.8); visual values point to DESIGN.md (§8.1–§8.6); path-independent WSL wrapper (§9.1, §9.2); TR-9 notification owner. TRD §3's full module layout kept |
| 2026-11-29 | 1.0.3 | The repository is `Mrunal-Shah7/whatsapp-expressive` and the core fork `Mrunal-Shah7/zapfast` (§3, §4.5, §11.2; owner, permanent) |
| 2026-11-30 | 1.0.4 | T-18: compileSdk is 37.1, decided by the scaffold (TR-002) |
| 2026-11-30 | 1.0.5 | The core fork (change 003, TR-024; owner's go-ahead, spec Question 1): base is `main` at `3f16d3f`, not v0.21.3; §4.1 replacements as built (audio stays, Android camera branch, key store through `keyring-core`, `directories` stays); §4.2 final module list, commands and seams; §4.3 openh264 builds; §4.4 cpal needs the JavaVM only when used; §9.1 packages (`cmake`; `libclang-dev`, `libasound2-dev`, `libpipewire-0.3-dev` for Linux builds); §9.2 core check; §12.4 `fastframe-log` stays; §15 TRD TR-1 to TRD TR-3 closed |
| 2026-12-01 | 1.0.6 | The bridge minimum (change 004, TR-025): §4.4's two `[VERIFY@M0]` answered (JavaVM: cpal and `reqwest`'s verifier, neither reached yet; TLS: bundled roots for `ureq`, platform verifier for `reqwest`), the lock-screen network note and `libc++_shared.so`; §4.5 lock re-seed; §5.1 the surface as built, `CoreConfig` without `device_name`, `FfiError` fields named `reason`; §5.5 events wait in the core's unbounded queue; §5.6 bindings from the host library; §6.3 the app starts the core until item 5; §11.1 `changes` and `instrumented` jobs; §12.1 the real archive and key paths; §12.4 redaction as built; §15 M0 status |
| 2026-12-02 | 1.0.7 | The connection service (change 006, TR-028; owner's answers in spec 006): T-19 typed DataStore for the linked flag; §5.1 `Reconnect`, `shutdown` delivers queued events; §5.5 `stop` on the lifecycle dispatcher, ordered `send`; §6.3 the lifecycle as built (the Application starts nothing; unlinked: only while on screen, 60 s grace; a missed stop ends the process); §7.2 titles, usable network, network rule, bounded watchdog, failure notification, `link_watch` on Android; §11.1 the service's instrumented tests and the result check |
| 2026-12-07 | 1.0.8 | Releases (change 008, TR-031; owner approved the wording in PR 16, 2026-12-07): §11.1 item 5 is the release build (single-use key, size reported, start-up check); §11.2 the core from the passing CI run, secrets in the `release` Environment, asset `zapfast-<version>-mapping.txt`, public repository, no Obtainium token |
| 2026-12-22 | 1.0.9 | Locations without map tiles (change 035, TR-062; owner's answers to intent 035 question 4 and spec 035 question 3): §7.11 the sender's map picture or ZapFast's drawn map card, no place-name lookup; §12.3 Kotlin's only network call is GIF previews |
| 2026-12-24 | 1.0.10 | App lock and locked chats (change 038, TR-066; owner accepted spec 038, PR 97): §7.8 search and the share picker always leave locked chats out, even while the folder is open; a locked conversation's hidden screens include its contact or group info and everything opened from it |
| 2026-12-26 | 1.0.11 | Voice notes (change 029, TR-056; owner agreed, plan 029 question 1): §7.1 the media playback service and its permission; §7.5 even bars for notes sent without a waveform, recordings in `filesDir/voice/outgoing/`; T-10, §5.1 `send_voice_file` as built; §8.6 28 bars |
