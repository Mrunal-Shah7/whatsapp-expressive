# Build note: the ZapFast core builds for Android, in our fork (TR-024)

Branch `feature/core-fork`, from `main` (this repository); `core-split` → `android-core` in
`Mrunal-Shah7/zapfast` ([Mrunal-Shah7/zapfast#1](https://github.com/Mrunal-Shah7/zapfast/pull/1)). Built
2026-11-30. Merged as PR 5 (merge `67f00ad`).

## Problem

Build-order item 2: the upstream core does not compile for Android, because its desktop window crates stop the
build. [spec.md](spec.md), [plan.md](plan.md).

## Cause

Upstream builds one way only: every desktop module and crate compiles unconditionally, and `winit` pulls in
`android-activity`, which fails for Android before Cargo reaches ZapFast's own code (TRD TR-1).

## Change

- **The fork** (`Mrunal-Shah7/zapfast`): `android-core` created at upstream `main`
  `3f16d3f471142a9616b2dbf88f550ff6632674d4` (2026-11-30; upstream had not moved since the spike). Nine commits on
  `core-split`, as the plan's table, merged by a pull request inside the fork
  ([Mrunal-Shah7/zapfast#1](https://github.com/Mrunal-Shah7/zapfast/pull/1), merge `82c77cf`):
  1. `build: split desktop and core features` (`Cargo.toml`);
  2. `refactor: share the backend's app items through shared.rs`;
  3. `feat: a waker the embedding app supplies`;
  4. `feat: compile the window's modules only for the desktop`;
  5. `feat: desktop-only commands and events only on the desktop`;
  6. `feat: the archive key comes from the store the embedder installs`;
  7. `feat: no camera on Android until the app supplies one`;
  8. `test: run window-only tests only on the desktop`;
  9. `ci: check the core-only build for Android` (`.github/workflows/android-core.yml`).

  Then, after the code review, two more on `core-fixes`
  ([Mrunal-Shah7/zapfast#2](https://github.com/Mrunal-Shah7/zapfast/pull/2)):
  10. `fix: keep upstream's doc comments on their items` (four had landed on the wrong item);
  11. `test: the core-only build opens no archive without a secret store`
      (`without_an_installed_store_no_archive_opens_and_no_key_is_made` in `src/archive/encryption.rs`).

  18 files changed and 4 new, as the spike: each commit took its files from the spike's final tree, and after the
  ninth no file differed from it. Fork settings: Actions switched on; `release`, `released-fixes`, `docs`,
  `triage-open-backlog`, `packaging` and `flatpak` disabled ("This workflow was disabled manually"); `ci` and
  `policy` on.
- **This repository:**
  - `.gitmodules`, `core/zapfast`: the submodule, pinned to the fork's merge commit
    `a5542465b2419a7d3fef31b26521db60577b8415` (`branch = android-core`; first `82c77cf`, then the review fixes).
  - `.github/workflows/core.yml`, `scripts/check-core.sh`, `scripts/wsl-build-core.ps1` (`-CheckCore`): the core
    check; `.github/workflows/ci.yml`: cargo-ndk pinned to 4.1.2, as in `core.yml`.
  - `scripts/build-core.sh` (bug found while building, fixed here): with `ANDROID_NDK_HOME` pointing at a folder
    without `source.properties`, the script died silently with exit 2 instead of naming the pinned NDK.
  - `rust/Cargo.toml`: the comment now says the core joins `zapfast-ffi` in item 3.
  - `TRD.md` 1.0.5 (owner's Question 1): base commit, §4.1, §4.2, §4.3, §4.4, §9.1, §9.2, §12.4, §15 TRD TR-1 to
    TRD TR-3 closed.
- **Docs:** `CLAUDE.md` (layout, the core-check command), the system map, the platform review
  ([10-platform.md](../../system-review/10-platform.md)), triage, the index, the handover.
- **WSL on this machine:** `cmake`, `libclang-dev`, `libasound2-dev`, `libpipewire-0.3-dev` installed (on D:); the
  fork cloned at `~/src/zapfast-fork` with Git for Windows' credential manager in its own git config.

## How it was checked

Every command in WSL (Rust 1.98.0, NDK r30 30.0.16248370, cargo-ndk 4.1.2), on `core-split` at `4b2702b`.

| Criterion | Result |
|---|---|
| AC-1 | `git ls-remote` on the fork: `android-core` at `3f16d3f4…`, which is upstream `main` (`git merge-base`) |
| AC-2 | `cargo ndk -t arm64-v8a -P 31 build --release --lib --locked --no-default-features --features core`: exit 0, 566 s cold |
| AC-3 | the same for `x86_64`: exit 0, 570 s |
| AC-4 | `cargo tree --target aarch64-linux-android --no-default-features --features core -e normal`: 453 crates; none of `eframe`, `winit`, `android-activity`, `rfd`, `arboard`, `open`, `fastframe-{shell,tray,titlebar,dock,desktop,instance,autostart,notifications,power,update}` |
| AC-5 | the 13 file-dialog commands, the 4 self-update commands, `OpenLog` and the 5 `Update*` events each carry `#[cfg(feature = "desktop")]` in `src/backend.rs` (commit 5), and their 18 worker arms likewise |
| AC-6 | `cargo test --locked --all-targets`: 2,682 passing test names on the base and 2,682 after; `diff` empty |
| AC-7 | `cargo test --locked --no-default-features --features core`: 1,402 library tests and `tests/presence.rs` (2) passed, 13 ignored; 1,403 with the second pull request's new test |
| AC-8 | `git log --no-merges 3f16d3f..android-core`: 11 commits (9, then 2 after the review); one `fix:`, its own commit; each merged by a fork pull request with CI green |
| AC-9 | [Mrunal-Shah7/zapfast#1](https://github.com/Mrunal-Shah7/zapfast/pull/1): upstream's `ci` (`quality`, `test (ubuntu-latest)`, `Dependency advisories`, `Nix package`) and `policy`, and the fork's `core-only build (arm64-v8a, x86_64)` and `core-only clippy and tests`: 7 passed; `compile (Debian 12)` and `compile (Windows arm64)` skipped (upstream runs them only off pull requests). No release, packaging, docs or issue workflow ran; the Actions page lists those six as Disabled. Merged with a merge commit, `82c77cf` |
| AC-10 | `git clone --recurse-submodules -b feature/core-fork` from GitHub into a temporary folder: `git submodule status` shows `core/zapfast` at `a5542465…`, which is `android-core`'s tip (`git merge-base --is-ancestor`) |
| AC-11 | [Mrunal-Shah7/whatsapp-expressive#5](https://github.com/Mrunal-Shah7/whatsapp-expressive/pull/5): `core` passed (1,190 s, cold cache: "Core-only build OK: arm64-v8a, x86_64"), and `docs`, `rust` and `android` passed. The push to `main` after the merge (`67f00ad`): `core` passed (808 s, with the cache) with `docs`, `rust` and `android` |
| AC-12 | the pull request that records this merge touches only `docs/`: its checks are `docs`, `rust` and `android`, with no `core` run |
| AC-13 | the TRD diff: changelog 1.0.5 |

Also run, upstream's own CI commands on `core-split`: `cargo fmt --all --check`; `cargo clippy --locked
--all-targets -- -D warnings` with default (123 s) and all features; `RUSTDOCFLAGS="-D warnings" cargo doc
--locked --all-features --no-deps`; `cargo build --locked --features demo`; `cargo test --locked --all-targets`
with default (2,661 library tests) and all features. All exit 0. Core only: `cargo clippy --locked --all-targets
--no-default-features --features core -- -D warnings` clean. `Cargo.lock` unchanged. Each of the nine commits was
checked as it was made (`cargo check --locked --all-targets`; the core-only `cargo check --lib` from the eighth).

CI time on the fork's pull request (GitHub's hosted runners, cold caches): `core-only build (arm64-v8a, x86_64)`
1,201 s, `core-only clippy and tests` 1,173 s; upstream's `test (ubuntu-latest)` 2,062 s, `quality` 828 s,
`Nix package` 2,537 s. `core.yml`'s 45-minute timeout leaves the same build more than twice its cold time.

In this repository: `.\scripts\wsl-build-core.ps1 -CheckCore -WithX86` → `Core-only build OK: arm64-v8a, x86_64`
(1,181 s cold, sources read from the Windows checkout). `check-core.sh`'s error paths: `--bogus` → "unknown
argument: --bogus", exit 2; an NDK folder without `source.properties` → the pin message, exit 1 (exit 2 and no
message before the fix, in both scripts); `core/zapfast/Cargo.toml` missing → "core/zapfast is empty: run git
submodule update --init", exit 1. `rust/`: `cargo fmt --all --check`, `cargo clippy --all-targets -- -D
warnings`, `cargo test` (1 passed). `.\scripts\wsl-build-core.ps1 -WithX86` still builds the bridge
(`arm64-v8a/libzapfast_ffi.so`, `x86_64/libzapfast_ffi.so`). Gradle: `spotlessCheck detekt lint`, `test`,
`:app:assembleDebug`: `BUILD SUCCESSFUL` (the Gradle 10 deprecation notice is TR-022's).

- **Hands-on:** none on a phone: the app does not change, and the APK does not contain the core (item 3).
- **Run log:** none.
- Test data created: none.

## Found while building

- `scripts/build-core.sh` (and the new `check-core.sh`, which copied it): under `set -euo pipefail`, a failed
  `sed` inside the command substitution that reads the NDK version ended the script with exit 2 and no message.
  Fixed in both; the wrong-NDK path now prints the pin and exits 1, checked before and after.
- A WSL `git status` inside `core/zapfast` lists every file as modified: the Windows checkout writes CRLF
  (`core.autocrlf=true`) and WSL's git does not convert. Windows' `git status` is clean, and the build reads CRLF
  sources fine. Run git for the submodule from Windows.
- CMake's Android support needs `ANDROID_NDK_HOME`, which only a login shell sets in WSL; scripts export it, CI
  sets it. Recorded in the system map.
- The spike found three things that revised the spec before the plan (spec, Revisions): the audio stack builds for
  Android, the camera has no Android backend, `directories` stays through `fastframe-fonts`; and 13 file-dialog
  commands, not 11.

## Not checked

- Linking: the core is built as an `rlib`, so its native libraries are compiled but not linked here; the probes
  linked them into a `cdylib`, and item 3 links the real thing.
- The core-only build running anywhere but its host tests: nothing embeds it until item 3. The no-store rule has a
  core-only test in the fork; the real Keystore store is item 3's.
- The fork's `.github/workflows/` after a future rebase: a workflow upstream adds later arrives enabled, so "never
  publishes" needs checking at each rebase (the sync script's job, TRD §4.5).
- Upstream's macOS and Windows test jobs: they run only on pushes to upstream's `main`, not on pull requests.

## Way back

In this repository, revert the merge: the submodule and the core check go. In the fork, `android-core` can be
reset to its base, which is a force-push and needs the owner's go-ahead; nothing else depends on it yet. No data
is involved.
