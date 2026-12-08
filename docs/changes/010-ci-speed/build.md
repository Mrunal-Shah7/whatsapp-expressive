# Build note: faster CI on pull requests (TR-033)

Branch `chore/ci-speed`, from `main` (`42944f3`). Built 2026-12-08. Merged as
[PR 19](https://github.com/Mrunal-Shah7/whatsapp-expressive/pull/19) (merge `bd2d0f7`), CI 6 of 6 green.

## Problem

Every pull request waited about 25 minutes for CI, docs-only ones included. Build-order items keep landing as pull
requests, so the wait repeats on every change.

## Cause

The `rust` job (`.github/workflows/ci.yml`) rebuilt the core on every run, whatever changed, and `android`,
`instrumented` and `release-build` wait for its `core-artifacts`. Times from the check runs of PRs 14 to 17:

| PR | What changed | `rust` | Whole run (first job start to last job end) |
|---|---|---|---|
| 14 | docs, scripts | 19 min 13 s | 22 min 09 s |
| 15 | docs | 15 min 11 s | 16 min 30 s |
| 16 | the release pipeline | 19 min 35 s | 24 min 29 s (not counting `instrumented`'s re-run) |
| 17 | docs only | 19 min 03 s | 20 min 28 s |

Inside the job, the core was compiled four times: host debug for clippy and the tests; again in `core/zapfast` with
`--no-default-features --features core` (its own target folder); arm64-v8a and x86_64 release through cargo-ndk; host
debug again for the UniFFI bindings. `cargo install cargo-ndk` compiled from source each time.

## Change

- **CI** (`.github/workflows/ci.yml`, `rust` job):
  - A cache key is worked out first: the core submodule's commit plus a hash of `rust/**`, `scripts/build-core.sh`
    and `ci.yml` itself (the checks' commands live there). If a run already built and checked those inputs, the
    jniLibs and bindings are restored from the cache and uploaded as `core-artifacts`, and every other step is
    skipped. The job still runs and reports, so a required `rust` check is never left pending.
  - On a miss everything runs as before, then the libraries are saved under the key. The save is the last step
    before the upload, so it happens only when fmt, clippy, the tests and the build passed.
  - Caches are scoped by GitHub: a pull request reads its own and `main`'s, `main` reads only its own. So `main`
    fills the cache for every later pull request, and `release.yml`, which reuses the `core-artifacts` of `main`'s
    CI run, always gets libraries that `main` built.
  - "Test the core" (core-only `cargo test`) runs only when the change moves the `core/zapfast` submodule. The fork's
    `android-core.yml` already runs core-only clippy and tests on every pull request into `android-core`, and the
    submodule only moves to commits merged there (CLAUDE.md, Conventions).
  - cargo-ndk 4.1.2 comes as a prebuilt binary (`taiki-e/install-action`) instead of `cargo install`.
  - `Swatinem/rust-cache` saves only from `main`, so pull requests stop pushing `main`'s build cache out of the
    repository's 10 GB.
- **Docs:** triage (TR-033), the platform review (CI), the handover.

## How it was checked

- **Commands:** `node scripts/check-docs.mjs`: `docs: no findings`. No local build: the change is CI-only.
- **CI runs:** see "Timings after". Run 2 proves the reuse path end to end: `android`, `instrumented` (the real core
  on the emulator) and `release-build` (the arm64 release APK and its start-up check) all passed with the libraries
  restored from the cache that run 1 saved.
- **What to expect:** a pull request that touches none of `rust/`, `core/`, `scripts/build-core.sh` or `ci.yml` now
  spends about 11 s in `rust` instead of 15 to 20 min; one that touches them still takes the full build (about
  18 min). Run 2 still ran `instrumented` and `release-build` because this branch changes the workflow; a docs-only
  pull request skips both, so its run should take about 2 minutes.

## Timings after

From this pull request's runs (PR 19):

| Run | Commit | `rust` | Whole run |
|---|---|---|---|
| 1, a cache miss (this workflow changed) | `aff298a` | 17 min 37 s (full build; "Test the core" skipped) | 21 min 07 s; `instrumented` failed on the known offline flake (`assertOffline`: the emulator still had a network) |
| 2, docs only: a cache hit | `5dc2ba5` | 11 s (restore and upload only) | 2 min 47 s; all six jobs green, `instrumented` and `release-build` included |

## Found while building

- Run 1's `instrumented` failed on the known flake: `assertOffline` found the emulator still online. Run 2 passed.
  Already noted as a follow-up in change 008's build note.

## Not checked

- The first push to `main` after the merge is a cache miss (`main` cannot read this branch's cache) and takes the full
  build once; pull requests reuse `main`'s cache after that. Not yet seen.
- A pull request that moves the core submodule ("Test the core" runs): no such change was made here.
- How much the prebuilt cargo-ndk saved on its own: job logs show step times only to the signed-in owner, and the
  rust job's total on a miss (17 min 37 s) is within the old range.
- `actionlint`: not run (no download without asking); GitHub parsed the workflow on push.

## Way back

Revert the merge. The caches age out on their own (GitHub drops a cache unused for 7 days).
