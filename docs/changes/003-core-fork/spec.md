# Spec: the ZapFast core builds for Android, in our fork

**Status:** Accepted (owner, 2026-11-30)
**Triage:** [TR-024](../../triage.md) · **Intent:** [intent.md](intent.md) · **Written:** 2026-11-30
**From:** [PRD](../../../PRD.md) D-06, §13 M0 · [TRD](../../../TRD.md) §4, §15 ·
[build order](../../README.md#build-order) item 2
**Modules:** [10 Platform](../../system-review/10-platform.md)
**EGM review:** spec 2026-11-30: 1 blocker, 22 major, 15 nit; 30 fixed, 0 contested, 0 escalated, 8 declined

<!-- Status becomes: Accepted (owner, YYYY-MM-DD) | Superseded by change NNN.
     EGM review becomes the result line written by the egm-gate skill, or: skipped (role, YYYY-MM-DD): reason.
     It must be one of those two before the status is Accepted.
     Behaviour as a user or caller sees it. How to build it belongs in plan.md. -->

## Summary

The owner's fork of ZapFast gains a build of its core that leaves out the desktop UI and integration code, and that
build compiles for Android phones (arm64) and the emulator (x86_64). The desktop build of the same branch still
builds and passes upstream's tests. ZapFast for Android takes the fork in as its core, and its CI checks, on pull
requests that touch the core or its build, that the core still compiles for Android.

The "caller" of this change is the developer and CI: no screen or app behaviour changes.

## What was found before writing this (2026-11-30)

Probes on upstream `main` `3f16d3f`, in WSL2 with Rust 1.98.0 and NDK r30; nothing in either repository changed:

- **The untouched core does not compile for Android.** `cargo ndk -t arm64-v8a -P 31 check --lib` stops at
  `android-activity` ("Either \"game-activity\" or \"native-activity\" must be enabled"), which the desktop
  windowing crate (winit, through eframe) pulls in. Cargo never reaches ZapFast's own code (TRD TR-1).
- **The native parts do build** for arm64 only, each in a throwaway `cdylib` crate built with
  `cargo ndk -t arm64-v8a -P 31 build --release` and upstream's exact dependency lines. This is evidence, not the
  check: TRD TR-2 and TRD TR-3 close by AC-2 and AC-3.
  - SQLCipher with vendored OpenSSL (`rusqlite` `bundled-sqlcipher-vendored-openssl`): built and linked, 113 s.
  - `openh264` 0.9: built, 18 s. So the intent's fallback (switching video encoding off) is not needed.
  - `whatsapp-rust` at upstream's pinned revision with upstream's features (`voip` included, so libopus): built and
    linked together with the bundled SQLCipher, 204 s. It needs `cmake` on the build machine, which WSL lacked
    (installed 2026-11-30); TRD §9.1's package list does not name it.
- **Where the core touches desktop code** (TRD §4.1, counted with grep):
  - `Waker` is a re-export of `fastframe_shell::Waker`.
  - `egui` types appear in 70 files, including the backend, the worker and calls. egui is pure Rust and a direct
    dependency (52 files `use egui`, 1 goes through `eframe::egui`), so those files need no edits.
  - The archive key comes from `platform_store()` (`src/archive/encryption.rs`), which builds one OS keyring store
    per desktop OS and has no other branch. The data folders come from `directories::ProjectDirs`;
    `AppDirs::under(root)` (`src/paths.rs`) already takes a given root instead.
  - Audio devices (voice notes and call audio) go through `fastframe-audio`, built on cpal; the camera through
    `linuxvideo` (Linux) and `nokhwa` (macOS, Windows).
  - 13 commands open a file dialog inside the core: the 10 `Pick*` commands, `SaveAttachmentAs`,
    `SaveAttachments` and `ExportChat`. The self-update commands and events (`Update*`) and opening the log file
    are desktop-only too. `appearance`, `clipboard` and `macos` are already compiled only on their own
    platforms.
  - `bindgen` (so `libclang`) is in the tree only for the Linux desktop build, through cpal's PipeWire backend
    (`libspa-sys`, `pipewire-sys`); nothing in the Android build needs it (`cargo tree -i bindgen`).

## What will change

- **The fork's `android-core` branch:** created in `Mrunal-Shah7/zapfast` from upstream `main` as it stands when
  the build starts (`3f16d3f` on 2026-11-30; the exact commit is recorded in `build.md`). Every change to upstream
  code lands on it by pull request inside the fork.
- **Two ways to build the core, chosen at build time:**
  - **Desktop** (the default, what `cargo build` does today): builds and passes upstream's tests as before (AC-6),
    including the desktop app binary.
  - **Core only** (`--no-default-features --features core`, TRD T-01): the library with no desktop UI or
    integration code (the crates in AC-4), and without the desktop binary.
- **Commands and events that only make sense on a desktop** do not exist in the core-only build: the 13 commands
  that open a file dialog (the 10 `Pick*`, `SaveAttachmentAs`, `SaveAttachments`, `ExportChat`), the self-update
  commands and events (`Update*`) and opening the log file (`OpenLog`). Code that sends one of them does not
  compile in that build, rather than failing at run time. The chat export itself (the archive's side) stays; the
  Android export (item 27) passes a destination instead of opening a dialog.
- **What the core-only build needs from whoever embeds it** (TRD §4.2's seams, decided here):
  - a `Waker`, to wake the caller when events are ready (a new seam);
  - the folders it may write to (the existing `AppDirs::under(root)`);
  - the store for the archive key: `platform_store()` gains a core-only branch that uses the store the embedder
    installed through `keyring-core`. No `CredentialStoreProvider` trait.

  Desktop builds keep finding these themselves, as today. The audio code (voice notes, call audio, through
  `fastframe-audio`, rodio and cpal) stays in the core-only build, because it builds for Android; the Android app
  does not use it, and items 14 and 25 decide whether it or the `CallAudioIo` seam carries Android audio. The
  camera module gains an Android branch that reports no cameras; `CameraSource` arrives with item 26. What the
  Android app supplies arrives with the bridge (item 3).
- **The fork's CI:** Actions are switched on in the fork. Upstream's `ci.yml`, unchanged, already runs the desktop
  build and tests on every pull request, including those into `android-core`. The core-only Android build for
  arm64 and x86_64 runs from a workflow file of the fork's own (a file upstream does not have, so rebases do not
  conflict on it). Upstream's publishing and housekeeping workflows are disabled in the fork's Actions settings,
  not by editing them (Question 3).
- **ZapFast for Android:** `core/zapfast` is a git submodule pointing at a commit on the fork's `android-core`.
  CI checks out submodules and compiles the core-only build for both Android ABIs on pull requests that touch
  `core/`, `.gitmodules`, `rust/`, `scripts/` or the workflow, and on every push to `main` (Question 2). It is the
  only check that sees a pinned commit after a rebase; in item 3 it folds into the `rust` job (Concerns).
  `scripts/build-core.sh` and the app are not linked to the core yet (item 3).
- **Docs:** the platform review, `CLAUDE.md` (clone with submodules, `cmake` in WSL), the
  [system map](../../system-map.md), the comment in `rust/Cargo.toml` (the core joins `zapfast-ffi` in item 3, not
  item 2), and the TRD edits approved in Question 1 (AC-13).

## What will not change

- **The app:** no behaviour change; the APK does not contain the core yet (item 3 links it).
- **The core's logic:** protocol, archive and worker logic behave as upstream's (TRD §4.2). In the core-only build
  on Android, a call finds no camera until item 26.
- **The desktop app** built from `android-core`: builds and passes upstream's tests as before.
- **Upstream:** nothing is proposed to `crmne/zapfast` (PRD D-01). The fork's `main` only ever mirrors upstream.
- **The bridge crate** `zapfast-ffi`: still the placeholder; it does not depend on the core until item 3.
- **Left for later items:** TRD §4.4's JavaVM/Context and webpki-roots checks and PRD F-ACT-3, F-CON-1 (item 3);
  TRD T-09's sticker format and the `[VERIFY@M0]`s in TRD §5.3 and §5.4 (the items that use them).

## Rules and edge cases

- **Patch size:** upstream-touching commits on `android-core` stay at 15 or fewer (TRD §4.2); going over is the
  owner's call. Each commit does one thing; bug fixes are separate commits titled `fix:`.
- **Both builds, every time:** a pull request into `android-core` is merged only when both the desktop build and
  the core-only Android build pass.
- **Rebase:** a monthly rebase onto upstream `main` (TRD §4.5) keeps both builds passing; a conflict is resolved in
  the fork before the submodule pointer moves. The rebase script itself is not part of this change.
- **The submodule pin** is an exact commit, never a branch tip, so a rebase does not change what ZapFast for
  Android builds until a pull request moves its pointer.
- **No secret store, no archive:** with no store installed, the core-only build fails to open the archive with an
  error; it never generates or keeps the key anywhere else, and never opens the archive unencrypted for lack of a
  store. Item 3's smoke test checks it with the real store.
- **A clone without submodules:** the app still builds, lints and tests, because nothing links the core yet; only
  the core check needs the submodule.
- **egui** stays in the core-only build as pure-Rust data types (TRD §4.1); eframe and winit go.
- **The fork is public** (forks of a public repository are), so it holds no secrets; CI uses no secrets.

## Alternatives considered

- **Gate desktop code by target (`not(target_os = "android")`) instead of a build option:** fewer flags, but the
  core-only build could then not be built or tested on a Linux desktop, which TRD §4.5's monthly check relies on
  (`cargo test --no-default-features --features core` on the host).
- **A vendored copy of the core in this repository** instead of a fork and submodule: no second repository, but
  every upstream update becomes a hand merge of about 221,000 lines (PRD D-06 chose the fork).
- **Upstreaming the split:** would make rebases nearly free, but the owner decided nothing goes upstream for now
  (PRD D-01, TR-017).
- **Starting from tag v0.21.3:** the TRD's named version and a released state, but 72 commits behind `main`, so the
  first rebase would carry them all; the owner chose `main` (intent).

## Risks and limits

- **Rebase conflicts:** the split touches `Cargo.toml`, `lib.rs` and the backend's command list, which upstream
  edits often. Limited by keeping the patch commits small and separate, and noticed by the fork's CI.
- **Hidden desktop coupling** deeper in the core: the core-only build may need more seams than TRD §4.2 lists; each
  one is a patch commit and is recorded in `build.md`.
- **Old pins after a rebase:** the rebase leaves earlier pinned commits on no branch, and GitHub may prune them,
  breaking old checkouts and the core commit shown in About (TRD §4.5). Keeping each pin reachable (for example a
  tag per pin) is the sync script's job, not this change's.
- **Unreleased base:** `main` may carry regressions not yet in a release; they are handled like any upstream
  change, at the next rebase.
- **CI time:** the native parts alone took up to 204 s cold in WSL (arm64); the whole core is not yet measured. It
  runs only when the paths in Question 2 change and on pushes to `main`; the measured time goes in `build.md`.
- **The build machine needs `cmake`** (for `whatsapp-rust`'s libopus, Android and desktop) **and, for any build on
  Linux (the desktop build and the core-only host tests), `libclang`, the ALSA headers and the PipeWire headers**
  (cpal's Linux backends; `bindgen` through PipeWire). The Android build needs none of the three. All were
  installed in WSL on 2026-11-30; documented in `CLAUDE.md` and the system map.
- **Unused audio code on Android:** cpal's Android backend is compiled in but nothing calls it. It needs the
  Android JavaVM when it opens or lists audio devices, so until items 14 and 25 decide, the bridge (item 3) must
  not expose a command that reaches audio devices (`calls::devices`, voice recording or playback). Item 3's TRD
  §4.4 check covers it.

## Acceptance criteria

| ID | When | Then | Checked by |
|---|---|---|---|
| AC-1 | The fork is listed | It has `android-core`, based on upstream `main` at the start of the build, with the base commit in `build.md` | `git ls-remote`, `git merge-base` |
| AC-2 | `cargo ndk -t arm64-v8a -P 31 build --release --lib --no-default-features --features core` runs in WSL | It succeeds | Command output in `build.md` |
| AC-3 | `cargo ndk -t x86_64 -P 31 build --release --lib --no-default-features --features core` runs in WSL | It succeeds | Command output in `build.md` |
| AC-4 | The core-only build's dependency tree for Android is listed | It contains none of `eframe`, `winit`, `android-activity`, `rfd`, `arboard`, `open`, or the desktop `fastframe-*` crates (`shell`, `tray`, `titlebar`, `dock`, `desktop`, `instance`, `autostart`, `notifications`, `power`, `update`). (The OS keyring stores, `linuxvideo` and `nokhwa` are already limited to desktop targets.) | `cargo tree` output in `build.md` |
| AC-5 | The core-only build's command and event lists are read | They have none of the 13 file-dialog commands, the four self-update commands, the five `Update*` events or `OpenLog` | The `cfg` lines on those variants, quoted in `build.md` |
| AC-6 | The desktop build (default) and upstream's tests run on Linux | Both pass, and the list of passing test names equals upstream `main`'s before the patches | The two lists and their diff in `build.md` |
| AC-7 | `cargo test --no-default-features --features core` runs on Linux | The tests run with a test waker, temporary folders and a test secret store, and pass; the number run is recorded in `build.md` | Command output in `build.md` |
| AC-8 | `android-core`'s commits since its base are listed | 15 or fewer non-merge commits, or more with the owner's agreement recorded in `build.md`; fixes titled `fix:`; each merged by a fork pull request with CI green | `git log`, the fork's PR list |
| AC-9 | A pull request into `android-core` | The fork's CI runs the desktop build and tests (upstream's `ci.yml`) and the core-only Android build for both ABIs (the fork's own workflow); no release, packaging or upstream-issue workflow runs | The fork's Actions page |
| AC-10 | ZapFast for Android is cloned with `--recurse-submodules` | `core/zapfast` is checked out at a commit on `android-core` | `git submodule status` |
| AC-11 | CI runs on this change's pull request, and on the push to `main` after it merges | The core-only build compiles for arm64 and x86_64, and every existing job passes | CI runs |
| AC-12 | A pull request touches only `android/` or `docs/` | The core check is skipped; the other jobs run | CI runs |
| AC-13 | The TRD is updated | It records: the base commit; TRD §4.2's final module and command list (its `[VERIFY@M0]`); TRD §4.3's openh264 result (its `[VERIFY@M0]`); whether `fastframe-log` stays in the core-only build (TRD §12.4's `[VERIFY@M0]`); `cmake`, and `libclang` for the Linux desktop build, in §9.1; TRD TR-1 to TRD TR-3 closed by AC-2 and AC-3; a §16 changelog line | The TRD diff |

## Concerns

- **TRD §11.1, staged:** until item 3, the core's tests run only in the fork's CI and this repository's check only
  compiles the core-only build; item 3 adds `cargo test --no-default-features --features core` to the `rust` job
  as §11.1 says, and the core check folds into that job.

## Questions for the owner

1. The TRD is your document. May I record this change's findings in it: the base commit (`main`, not v0.21.3), the
   final §4.2 module and command list, `cmake` and `libclang` in §9.1, and the results of the `[VERIFY@M0]` items
   it answers (TRD TR-1, TRD TR-2, TRD TR-3, the §4.2 list), with a changelog line?
   **Answer (owner, 2026-11-30):** Yes: record the base commit, the final §4.2 list, `cmake` and `libclang` in
   §9.1, and the `[VERIFY@M0]` results, with a changelog line. (`libclang` scoped to the Linux desktop build: EGM
   review, owner 2026-11-30.)
2. Compiling the core takes several minutes per ABI. Should ZapFast for Android's CI compile it on every pull
   request, or only when `core/`, `rust/`, `scripts/` or the workflow change, and on every push to `main`?
   **Answer (owner, 2026-11-30):** Only when relevant: on pull requests that touch `core/`, `rust/`, `scripts/` or
   the workflow, and on every push to `main`. (`.gitmodules` added to the paths: EGM review, owner 2026-11-30.)
3. Upstream's workflows come with the fork. Should the publishing and upstream-housekeeping ones (release,
   packaging, Flatpak, issue triage, released-fixes) be switched off in the fork, keeping only its CI and the new
   Android check?
   **Answer (owner, 2026-11-30):** Switch them off: the fork keeps its build/test CI and the new Android check, and
   never publishes.

## Revisions

- **2026-11-30 (owner, while planning):** a local spike showed the audio stack (`fastframe-audio`, rodio, cpal)
  builds for Android arm64, and that the camera module has no Android backend. The owner chose to keep the audio
  code in the core-only build (saving about 20 gated sites in `calls.rs`, `video.rs`, `archive.rs` and
  `call_tones.rs`) and to give the camera an Android branch that reports no cameras (one file instead of 9 sites
  in `calls.rs`). Changed: the embedder bullet, "The core's logic", AC-4 (no longer lists `fastframe-audio` and
  `cpal`), the build-machine risk, and a new risk on unused audio code.
- **2026-11-30 (while planning, a correction of fact):** the spike found 13 commands that open a file dialog, not
  11: the 10 `Pick*` plus `SaveAttachmentAs`, `SaveAttachments` and `ExportChat`. "What was found", the commands
  bullet and AC-5 now name them; the rule (desktop-only commands do not exist in the core-only build) is
  unchanged.
- **2026-11-30 (owner, while planning):** `directories` stays in the core-only build: `fastframe-fonts`, which the
  core keeps for its fonts and emoji, depends on it, and it is a path-lookup crate with no desktop UI. AC-4 no
  longer lists it. The embedder still passes the folders (`AppDirs::under`).
