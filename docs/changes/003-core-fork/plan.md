# Plan: the ZapFast core builds for Android, in our fork

**Status:** Built (agreed: engineer, 2026-11-30)
**Triage:** [TR-024](../../triage.md) · **Spec:** [spec.md](spec.md) · **Branch:** `feature/core-fork` from `main`
(this repository); `android-core` from upstream `main`, with one feature branch `core-split` (in
`Mrunal-Shah7/zapfast`)
**EGM review:** plan 2026-11-30: 1 blocker, 10 major, 7 nit; 17 fixed, 0 contested, 0 escalated, 1 declined

<!-- Status becomes: Agreed (engineer, YYYY-MM-DD) | Building | Built | Merged (PR n) | Dropped: reason.
     EGM review becomes the result line written by the egm-gate skill, or: skipped (role, YYYY-MM-DD): reason.
     It must be one of those two before the status is Agreed.
     No file changes before Agreed. Ready when someone else could build from this alone, without making a choice. -->

## Detailed Implementation Plan

This plan comes from a local spike (2026-11-30): a scratch worktree of upstream `main` `3f16d3f` in WSL
(`~/spike/zapfast-core`, never pushed), patched by script, then checked. Result, with the patch as this plan
describes it:

- core only (`--no-default-features --features core`): `cargo check --lib` clean for the Linux host,
  `aarch64-linux-android` and `x86_64-linux-android`; `cargo clippy --locked --all-targets -- -D warnings` clean;
  `cargo test` passed 1,402 library tests and `tests/presence.rs`;
- desktop, with upstream's own CI commands: `cargo fmt --all --check`; `cargo clippy --locked --all-targets -- -D
  warnings` with default and with all features; `RUSTDOCFLAGS="-D warnings" cargo doc --locked --all-features
  --no-deps`; `cargo build --locked --features demo`; `cargo test --locked --all-targets` with default and with
  all features (2,661 library tests and every integration test passed). `Cargo.lock` did not change.

Every file and site below is what the spike needed; nothing here is a guess about upstream's code. The reference
for exact text is the spike's scripts in this folder: [spike-setup.sh](spike-setup.sh) (it makes the crates
optional and adds the features with [spike-cargo.py](spike-cargo.py), and puts the module gates in `lib.rs`), then
[spike-patch.py](spike-patch.py) (everything else). The build re-does each change by hand as the commits below, on
the real branch, and runs `cargo fmt --all` before each commit.

### Two repositories

- **The fork** (`Mrunal-Shah7/zapfast`, a public fork of `crmne/zapfast`): branch `android-core` is created from
  upstream `main` at the commit current when the build starts (`3f16d3f` if upstream has not moved). The changes
  go on a branch `core-split` cut from it, as the commits in "Order of work", and reach `android-core` by one pull
  request inside the fork (`core-split` → `android-core`), merged with a merge commit once CI is green.
- **This repository** (`Mrunal-Shah7/whatsapp-expressive`): branch `feature/core-fork` (already cut; it holds the
  intent, spec and this plan). It gains the submodule, the core check and the docs, and reaches `main` by a pull
  request.

Pushes, pull requests and merges (steps 1, 11, 15) run under the owner's go-ahead given in this session
(CLAUDE.md, Safety); pull requests are opened and merged in the browser.

### Files that change

**In the fork** (18 changed, 4 new: `shared.rs`, `app_core.rs`, `core_waker.rs`, `android-core.yml`; about 190
lines added and 35 removed in the spike):

| File | Change |
|---|---|
| `Cargo.toml` | edited. `[features]`: `default = ["desktop"]`; `desktop = ["dep:eframe", "dep:rfd", "dep:arboard", "dep:open", "dep:fastframe-shell", "dep:fastframe-tray", "dep:fastframe-titlebar", "dep:fastframe-dock", "dep:fastframe-desktop", "dep:fastframe-instance", "dep:fastframe-autostart", "dep:fastframe-notifications", "dep:fastframe-power", "dep:fastframe-update", "dep:wl-clipboard-rs", "dep:winit", "dep:tray-icon"]`; `core = []` (a marker: core-only is `--no-default-features --features core`); `demo = ["desktop"]`. `optional = true` on each of those crates (`winit` and `wl-clipboard-rs` in the Linux target section, `tray-icon` in the macOS one). `egui` gains the `serde` feature (it came only through eframe's `persistence`). `[[bin]] zapfast` gets `required-features = ["desktop"]`; `[[test]]` entries `packaging_macos` and `update_flags` (new) and `macos_menu` (existing) get `required-features = ["desktop"]` (they need macOS packaging, the desktop binary, or `app::App`). |
| `src/lib.rs` | edited. `#[cfg(feature = "desktop")]` on the line above 16 modules: `ui`, `app`, `account`, `demo`, `macos`, `autostart`, `single_instance`, `clipboard`, `opener`, `notify`, `updates`, `media_pause`, `backdrop`, `appearance`, `a11y`, `announcer`; existing cfgs (`demo`'s `any(test, feature = "demo")`, the target cfgs) stay below it. New `pub mod shared;`. Core-only `app` stand-in: `#[cfg(not(feature = "desktop"))] #[path = "app_core.rs"] pub mod app;`. `#[cfg(not(feature = "desktop"))] mod core_waker;`. Under the file's doc comment, `#![cfg_attr(not(feature = "desktop"), allow(dead_code))]` (14 helpers only the desktop calls). |
| `src/shared.rs` | new. Moved from `app.rs`, unchanged in value: `PAGE` (60), `AttachmentId` (`u64`), `ComposerMention` (fields become `pub(crate)`), and `is_view_once_photo_file(path)`. |
| `src/app_core.rs` | new. The core-only `app`: re-exports `AttachmentId`, `ComposerMention`, `PAGE` from `shared`, and an empty `enum Pending` whose `is_view_once_photo_file` calls `shared`'s. So `backend`, `worker` and `model` keep naming `crate::app::…` unchanged. |
| `src/core_waker.rs` | new. The core-only `Waker`: `Clone + Default + Debug`, holding `Option<Arc<dyn Fn() + Send + Sync>>`; `Waker::new(f)` and `wake()`. Kept code uses only `wake`, `clone` and `default` (by grep, outside `ui`, `app` and `demo`). |
| `src/app.rs` | edited. The four moved items become `pub use crate::shared::{…}`; `Pending::is_view_once_photo_file` calls `shared`'s. |
| `src/backend.rs` | edited. `pub use fastframe_shell::Waker;` gated, with `pub use crate::core_waker::Waker;` for core-only. Gated `Command` variants: the 10 `Pick*` (`PickFiles`, `PickStickerArchive`, `PickNotificationSound`, `PickChatSound`, `PickDownloadFolder`, `PickWallpaperImage`, `PickProfilePicture`, `PickGroupPicture`, `PickNewGroupPicture`, `PickStickerPicture`), `SaveAttachmentAs`, `SaveAttachments`, `ExportChat`, `OpenLog`, and `CheckForUpdates`, `InspectUpdate`, `DownloadUpdate`, `InstallUpdate`. Gated `Event` variants: `UpdateAvailable`, `UpdateSupport`, `UpdateProgress`, `UpdateDownloaded`, `UpdateInstalling`. `attach_demo_window` gated. |
| `src/backend/worker.rs` | edited. `#[cfg(feature = "desktop")]` on the match arm of each gated command (18 arms). |
| `src/backend/worker/new_group.rs` | edited. `pick_new_group_picture` gated. |
| `src/backend/worker/chat_export.rs` | edited. `begin_chat_export` (it opens the save dialog) and its test `withheld_exports_never_open_a_picker_and_stale_callbacks_leave_new_work_alone` gated. The archive's export itself (`archive/chat_export.rs`) stays. |
| `src/model.rs` | edited. Variant `MessageCursor(crate::ui::list_nav::Step)` gated (a keyboard action of the window). |
| `src/app_lock.rs` | edited. Variant `Deferred::Message(crate::notify::NotificationTarget)` gated (a clicked desktop notification). |
| `src/theme.rs` | edited. `sidebar()` calls a new private `backdrop_active()` (desktop: `crate::backdrop::active()`; core-only: `false`). Gated: the `fastframe_titlebar::install(ctx)` statement, `traffic_light_inset`, `drawn_titlebar`, `chrome_in_headers`, `caption_footprint`, `preview_titlebar`; the two `#[cfg(any(test, feature = "demo"))]` focus-naming statements become `all(feature = "desktop", any(test, feature = "demo"))`. |
| `src/paths.rs` | edited. `adopt_previous_names` gated (it reads eframe's storage folders). `discover` stays compiled (`directories` builds for Android and `fastframe-fonts` keeps it in the tree anyway); the embedder uses `AppDirs::under(root)`. |
| `src/settings.rs` | edited. `window_geometry`, `set_window_geometry` and their tests `the_window_geometry_defaults_to_unset` and `the_window_geometry_round_trips_through_the_settings_file` gated (the fields stay, so settings files round-trip). |
| `src/util.rs` | edited. `gnome()` returns `None` in core-only (no GNOME clock setting). |
| `src/archive/encryption.rs` | edited. Upstream's `platform_store()` gets `#[cfg(feature = "desktop")]`, its body unchanged. A core-only `platform_store()` above it returns `keyring_core::get_default_store()` (as `Arc<dyn CredentialStoreApi>`), and with none installed fails with "No secret store is installed for the archive key". No key is created and the archive does not open. |
| `src/camera.rs` | edited. New `#[cfg(target_os = "android")] mod backend`: `list()` is empty; `Camera` is an empty enum whose `open` returns "This device has no camera ZapFast can open". The nokhwa backend's `cfg` becomes `not(any(target_os = "linux", target_os = "android"))`. `calls.rs` is untouched. |
| `src/audio.rs`, `src/backend/worker/blocking.rs`, `src/bidi.rs` | edited. One test each gated (`a_stepped_recorder_records_without_asking_for_frames`, `blocked_contact_mapping_never_exposes_a_locked_contact_between_events`, `message_bubbles_follow_the_bidi_algorithm_on_every_row`): they need `Waker::attach`, `App::headless` or `demo`. |
| `.github/workflows/android-core.yml` | new (a file upstream does not have). `on: pull_request: branches: [android-core]` and `workflow_dispatch`; `permissions: contents: read`; `concurrency: android-core-${{ github.ref }}`, cancelling superseded pull-request runs; no secrets. Job `android` (`ubuntu-latest`, `timeout-minutes: 60`): `actions/checkout@v7`; `rustup show active-toolchain \|\| rustup toolchain install` then `rustup target add aarch64-linux-android x86_64-linux-android` (upstream's `rust-toolchain.toml` names no targets); `Swatinem/rust-cache@v2`; NDK `30.0.16248370` by `sdkmanager` and `ANDROID_NDK_HOME` in `$GITHUB_ENV` (as this repository's `ci.yml`); `cargo install cargo-ndk --version 4.1.2 --locked`; `cargo ndk -t arm64-v8a -t x86_64 -P 31 build --release --lib --locked --no-default-features --features core`. Job `core-tests` (`ubuntu-latest`, `timeout-minutes: 60`): checkout, toolchain, cache as above; `sudo apt-get install -y libasound2-dev libpipewire-0.3-dev clang libclang-dev cmake`; `cargo clippy --locked --all-targets --no-default-features --features core -- -D warnings`; `cargo test --locked --no-default-features --features core`. |

Fork settings (not files): Actions switched on; workflows `release`, `released-fixes`, `docs`,
`triage-open-backlog`, `packaging`, `flatpak` disabled from the Actions page. `docs` is among them because it
publishes GitHub Pages (`pages: write`) on pushes to `main`, which the owner's answer to Question 3 ("never
publishes") covers. `ci` and `policy` stay on (`policy` checks dependency sources; this change adds none).

**In this repository:**

| File | Change |
|---|---|
| `.gitmodules`, `core/zapfast` | new. Submodule `core/zapfast`, URL `https://github.com/Mrunal-Shah7/zapfast.git`, `branch = android-core`, pinned to the merge commit of the fork pull request. |
| `.github/workflows/core.yml` | new. `on: pull_request` with `paths: [core/**, .gitmodules, rust/**, scripts/**, .github/workflows/core.yml]`, and `push: branches: [main]` (no path filter). `permissions: contents: read`; `concurrency` as `ci.yml`. Job `core` (`ubuntu-latest`, `timeout-minutes: 45`, `env: NDK_VERSION: 30.0.16248370`): `actions/checkout@v4` with `submodules: true`; in `core/zapfast`, `rustup show active-toolchain \|\| rustup toolchain install` and `rustup target add aarch64-linux-android x86_64-linux-android`; `Swatinem/rust-cache@v2` with `workspaces: core/zapfast`; the NDK step as `ci.yml`'s `rust` job; `cargo install cargo-ndk --version 4.1.2 --locked`; `CARGO_TARGET_DIR="$GITHUB_WORKSPACE/core/zapfast/target" scripts/check-core.sh --with-x86`. Not made a required check (a filtered workflow that does not run would block merging). |
| `.github/workflows/ci.yml` | edited. The `rust` job's `cargo install cargo-ndk --locked` gains `--version 4.1.2`, so both checks use the same cargo-ndk. |
| `scripts/check-core.sh` | new, mode `100755` (`git update-index --chmod=+x`). Arguments: `--with-x86` only (anything else: "unknown argument: …", exit 2); `WITH_X86=1` works too, as in `build-core.sh`. Reads `NDK_VERSION` from `scripts/build-core.sh` with `sed -n 's/^NDK_VERSION="\(.*\)"$/\1/p'`; checks `ANDROID_NDK_HOME` against it with `build-core.sh`'s two messages. If `core/zapfast/Cargo.toml` is missing: "core/zapfast is empty: run git submodule update --init", exit 1. For each target, if `rustup target list --installed` (run in `core/zapfast`) lacks it: "Missing Rust target <t>: rustup target add <t>", exit 1. `CARGO_TARGET_DIR` defaults to `$HOME/.cache/zapfast-core-target` (the Linux disk, apart from the bridge's). Runs, in `core/zapfast`, `cargo ndk -t arm64-v8a [-t x86_64] -P 31 build --release --lib --locked --no-default-features --features core`, then prints "Core-only build OK: arm64-v8a" (", x86_64" with the flag). |
| `scripts/wsl-build-core.ps1` | edited. New switch `-CheckCore`: runs `scripts/check-core.sh` instead of `build-core.sh`; a help example `.\scripts\wsl-build-core.ps1 -CheckCore -WithX86`; the failure message names the script that ran. |
| `rust/Cargo.toml` | edited. The comment: the core joins `zapfast-ffi` as a path dependency in build-order item 3. |
| `CLAUDE.md` | edited. Clone with `--recurse-submodules`; a "Check the core (both ABIs)" row in "Commands": `.\scripts\wsl-build-core.ps1 -CheckCore -WithX86`, healthy output "Core-only build OK: arm64-v8a, x86_64"; WSL packages `cmake`, `libclang-dev`, `libasound2-dev`, `libpipewire-0.3-dev`. |
| `docs/system-map.md`, `docs/system-review/10-platform.md` | edited. The submodule, the core check, the fork's workflow, the two builds; the review's Planned changes row. |
| `TRD.md` | edited (Question 1): base commit in the header; §4.1's table (audio stays, camera has an Android branch, the key store is the installed `keyring-core` store, `directories` stays); §4.2's module list, item 4's seams (`Waker` now, the key store through `keyring-core`, `CameraSource` and `CallAudioIo` later, no `CredentialStoreProvider`) and the desktop-only commands; §4.3 openh264 builds; §9.1 packages; §9.2's Rust-tests row; §12.4 `fastframe-log` stays in the core-only build; §15 "TRD TR-1: closed by change 003 (AC-2, AC-3)", the same for TRD TR-2 and TRD TR-3; a §16 changelog line. |
| `docs/changes/003-core-fork/plan.md`, `spike-setup.sh`, `spike-cargo.py`, `spike-patch.py` | new; committed with the plan, before any code. |
| `docs/changes/003-core-fork/build.md` | new. |
| `docs/triage.md`, `docs/README.md`, `docs/handover.md` | edited. States. |

Migrations: none.

### Order of work

**A. The fork** (in WSL, clone `~/src/zapfast-fork` of `Mrunal-Shah7/zapfast` with `upstream` = `crmne/zapfast`;
every command with `ANDROID_NDK_HOME` exported, since CMake's Android support needs it and a non-login WSL shell
does not set it):

1. Fetch upstream; record `upstream/main`'s commit as the base (`build.md`). Push `android-core` at that commit to
   the fork. In the fork's settings, switch Actions on and disable the six workflows (in the browser). AC-6's
   baseline, each passing test as `<source> <name>` (doc tests are outside `--all-targets`, as in upstream's CI;
   checked on the spike's output: 1,404 names):

   ```bash
   cargo test --locked --all-targets 2>&1 \
     | awk '/^ *Running /{bin=($2=="unittests")?$3:$2} /^test .* \.\.\. ok$/{print bin" "$2}' \
     | sort > ~/core-tests-before.txt
   ```
2. Cut `core-split` from `android-core`. Commit 1 `build: split desktop and core features`: all of `Cargo.toml`.
3. Commit 2 `refactor: share the backend's app items through shared.rs`: `shared.rs`, `app.rs`, and
   `pub mod shared;` in `lib.rs`.
4. Commit 3 `feat: a waker the embedding app supplies`: `core_waker.rs`, the `Waker` re-export in `backend.rs`,
   `mod core_waker;` in `lib.rs`.
5. Commit 4 `feat: compile the window's modules only for the desktop`: the 16 module gates, the `app` stand-in and
   the `dead_code` attribute in `lib.rs`; `app_core.rs`; `model.rs`; `app_lock.rs`; `theme.rs` (focus statements
   included); `paths.rs`; `settings.rs` with its two tests; `util.rs`; `attach_demo_window` in `backend.rs`.
6. Commit 5 `feat: desktop-only commands and events only on the desktop`: the 23 variants in `backend.rs`, the 18
   arms in `worker.rs`, `new_group.rs`, `chat_export.rs` with its test.
7. Commit 6 `feat: the archive key comes from the store the embedder installs`: `encryption.rs`.
8. Commit 7 `feat: no camera on Android until the app supplies one`: `camera.rs`.
9. Commit 8 `test: run window-only tests only on the desktop`: the `audio`, `blocking` and `bidi` tests. From here
   the core-only build passes for the host and both Android ABIs.
10. Commit 9 `ci: check the core-only build for Android`: `android-core.yml`.
11. Before pushing, in this order: upstream's commands (`cargo fmt --all --check`; `cargo clippy --locked
    --all-targets -- -D warnings`, and again with `--all-features`; `RUSTDOCFLAGS="-D warnings" cargo doc --locked
    --all-features --no-deps`; `cargo build --locked --features demo`; `cargo test --locked --all-targets`, and
    again with `--all-features`), then the core-only ones (`cargo clippy --locked --all-targets
    --no-default-features --features core -- -D warnings`; `cargo test --locked --no-default-features --features
    core`; the two `cargo ndk` builds; AC-4's `cargo tree`), then AC-6's list into `~/core-tests-after.txt` and
    `diff`. Push `core-split`; open the pull request into `android-core` in the fork; wait for upstream's `ci` and
    `policy` and the new workflow; merge with a merge commit.

After each commit, `cargo check --locked --all-targets` (desktop) passes, and from commit 8 also the core-only
`cargo check --lib`; the tests run at step 11.

**B. This repository** (on `feature/core-fork`):

12. `git submodule add -b android-core https://github.com/Mrunal-Shah7/zapfast.git core/zapfast`, then check out
    the merge commit from step 11 in it. Commit `build: add the core fork as a submodule (TR-024)`.
13. `scripts/check-core.sh`, the `-CheckCore` switch, `.github/workflows/core.yml`, the cargo-ndk pin in `ci.yml`.
    Run `.\scripts\wsl-build-core.ps1 -CheckCore -WithX86`. Commit `ci: check that the core builds for Android
    (TR-024)`.
14. Docs: `rust/Cargo.toml` comment, `CLAUDE.md`, system map, platform review, TRD edits, `build.md`, triage,
    README, handover. `node scripts/check-docs.mjs`. Commit `docs: record the core fork (TR-024)`.
15. Push; open the pull request; check AC-11 on it (the `core` job runs and passes; the other jobs pass) and note
    the `core` job's time for `build.md`. Merge. Then check AC-11's push half on `main`, and AC-12 with the next
    pull request that touches only `docs/` (or a throwaway one, closed unmerged).

### Risks

- **Upstream moved before the build starts:** run `spike-setup.sh` on a copy at the new commit to find the sites
  that moved (it reports "NO MATCH" for each), then redo those by hand. Riskiest step: 6 (commit 5: 23 variants and
  18 arms in upstream's busiest files).
- **An upstream workflow fails in the fork for fork-only reasons** (for example a job that needs upstream's
  secrets or runners): seen on the first pull request. That job is disabled in the fork's settings only with the
  owner's agreement, recorded in `build.md`; upstream's files stay untouched.
- **Linking:** `cargo ndk build --lib` builds the core as an `rlib`, so native libraries are compiled but not
  linked here. The probes linked SQLCipher, OpenSSL, libopus and openh264 into a `cdylib` already; the real link is
  item 3's (`zapfast-ffi`).
- **Rebase cost:** in `backend.rs` and `worker.rs` every change is an attribute on its own line, which git merges
  around unless upstream edits that line or the one beside it. `app.rs` is the exception: four definitions become
  re-exports, so an upstream edit to them conflicts. Noticed at the monthly rebase by both builds.
- **Desktop behaviour:** the only desktop-visible edits are the moved items (same values) and `backdrop_active()`
  (same call). AC-6's test-name comparison and upstream's `ci` catch a slip that an upstream test covers.
- **`directories` in the Android tree:** it comes through `fastframe-fonts` (kept: `theme` and `fastframe-emoji`
  use it). It is a path-lookup crate with no desktop UI and builds for Android; AC-4 no longer lists it (owner,
  2026-11-30; spec Revisions).

### Proof

| Criterion | Shown by |
|---|---|
| AC-1 | `git ls-remote` on the fork, `git merge-base android-core upstream/main` (step 1) |
| AC-2 | `cargo ndk -t arm64-v8a -P 31 build --release --lib --locked --no-default-features --features core` output (step 11) |
| AC-3 | the same with `-t x86_64` (step 11) |
| AC-4 | `cargo tree --target aarch64-linux-android --no-default-features --features core -e normal --prefix none`, checked for each named crate (step 11) |
| AC-5 | the `cfg` lines on the gated variants, quoted from `backend.rs` (step 6) |
| AC-6 | `~/core-tests-before.txt` (step 1) and `~/core-tests-after.txt` (step 11), and their `diff` |
| AC-7 | `cargo test --locked --no-default-features --features core` output and count (step 11) |
| AC-8 | `git log --no-merges --oneline <base>..android-core` (9 commits; 11 after the review's second pull request) and the fork's pull requests |
| AC-9 | the fork pull request's checks list (step 11) and the Actions page showing the six workflows disabled |
| AC-10 | `git clone --recurse-submodules` into a temporary folder, `git submodule status` (step 15) |
| AC-11 | this repository's pull request checks, and the `main` push run (step 15) |
| AC-12 | a pull request touching only `docs/` shows no `core` run (step 15) |
| AC-13 | the TRD diff (step 14) |

The `core` job's measured time goes in `build.md` (spec, Risks).

Commands: in WSL, the fork's checks in step 11; in this repository, `.\scripts\wsl-build-core.ps1 -CheckCore
-WithX86`, `.\gradlew spotlessCheck detekt lint`, `.\gradlew test`, `.\gradlew :app:assembleDebug`, and
`node scripts/check-docs.mjs`. Hands-on: none on a phone; the app does not change (the APK does not contain the
core). The way back: the submodule is removed by reverting the merge; the fork branch stays.

### Rejected alternatives

- **Gating whole modules exactly as TRD §4.2 lists them** (`theme`, `camera`, `wallpaper` included): `settings`
  and `markup` need `theme`'s types, `calls` needs `camera`, so gating them means edits in those busy files.
  Keeping them, with the titlebar parts of `theme` gated and an Android camera branch, touches fewer lines.
- **Moving the backend's `app` items and changing every `crate::app::…` path** in `backend`, `worker` and `model`:
  15 edited lines in upstream's busiest files. The `app_core.rs` stand-in keeps those paths as they are.
- **A copy of the four items in `app_core.rs`** instead of moving them to `shared.rs`: no edit to `app.rs`, but
  `PAGE` could then differ silently between the two builds after an upstream change.
- **Gating audio and the camera by feature** (the spec before its revision): about 20 audio sites and 9 camera
  sites in `calls.rs`, `video.rs`, `archive.rs` and `call_tones.rs`. The owner chose to keep them (spec,
  Revisions).
- **Editing upstream's `platform_store()` in place:** the first spike did; a separate core-only function leaves
  upstream's body untouched and gives the embedder its own error message.
- **One check job in `ci.yml` with a path filter step** (for example `dorny/paths-filter`): a third-party action
  for what GitHub's own `paths` filter on a separate workflow does.
- **Extending `scripts/build-core.sh`:** it builds the bridge for the app; mixing in a check that builds the core
  alone would change what it does before item 3 joins them.
- **A push trigger on the fork's workflow** (EGM, declined): a rebase is checked by the sync script's builds and
  by this repository's core check when the pointer moves.

## Decided while building

- **`scripts/build-core.sh` fixed too** (2026-11-30): it and `check-core.sh` died silently with exit 2 when the NDK
  folder had no `source.properties`; both now print the pin message and exit 1. Not in the file list above; the
  same three lines in each script, and a bug in code this change copies.
- **Fork commits made by script** (`wsl-fork-commits.sh`, kept in the session's scratchpad): each commit took its
  files from the spike's final tree, with `lib.rs` and `backend.rs` built up across commits 2 to 5; after the
  ninth no file differed from the spike's. Each of the nine was checked as it was made (`cargo check --locked
  --all-targets`, and the core-only `cargo check --lib` from the eighth), so the history can be bisected.
- **The `desktop` cfg sits below existing cfgs**, not above them (`demo`'s in `lib.rs`, and on
  `attach_demo_window` and `preview_titlebar`): attribute order does not change what compiles.
- **`android-core.yml`** runs `apt-get update` before installing packages, and names cargo-ndk's version in an
  `env` entry.
- **A second fork pull request** (`core-fixes`), after the code review: two commits, `fix: keep upstream's doc
  comments on their items` (four comments had landed on the wrong item) and `test: the core-only build opens no
  archive without a secret store`. That makes 11 non-merge commits, within the 15.
