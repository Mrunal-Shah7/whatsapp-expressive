# Build note: CI's build cache keys only on the pinned Rust (TR-034)

Branch `fix/ci-rust-cache-key`, from `main` (`cd0d497`). Built 2026-12-09. Merged as
[PR 21](https://github.com/Mrunal-Shah7/whatsapp-expressive/pull/21) (merge `2dc1481`), CI 6 of 6 green.

## Problem

PR 20, a docs-only pull request opened right after change 010 merged, spent 45 min 50 s in CI's `rust` job, more
than twice any earlier full build.

## Cause

`Swatinem/rust-cache` restored nothing ("No cache found"). Its key hashes every installed Rust toolchain, and the
runner image ships its own stable Rust next to the project's pinned 1.98.0 (`rust/rust-toolchain.toml`). The log of
PR 20's run listed both, 1.98.0 and 1.100.1. When the runner image moves stable, the key changes, `main`'s cache saved
under the older stable stops matching, and clippy (8 min 48 s) and the tests (11 min 10 s) compile everything again.
This is likely why even docs-only pull requests took about 19 minutes before change 010.

## Change

- **CI** (`.github/workflows/ci.yml`, `rust` job, the toolchain step): after installing the pinned toolchain, make it
  the default and uninstall every other toolchain, then list what is left. The cache key then depends only on 1.98.0
  and the lockfiles. The step runs only when the core is rebuilt (change 010), so it costs nothing on a cache hit.
- **Docs:** triage (TR-034), the index, the handover.

## How it was checked

- **Commands:** `node scripts/check-docs.mjs`: `docs: no findings`. No local build: the change is CI-only.
- **CI runs:** see "Timings". Read in the job log through the owner's Chrome.

## Timings

| Run | `rust` | Whole run |
|---|---|---|
| PR 21, run 1 (`fc4e917`): both caches missed (the workflow changed; rust-cache's key is new) | 59 min 07 s | 61 min 38 s, all six jobs green |
| PR 21, run 2 (`b39c0b0`, docs only): the core reused | 14 s | 3 min 53 s; `instrumented` failed on the known offline flake and passed on a re-run |

In that run the toolchain step uninstalled `stable-x86_64-unknown-linux-gnu` and listed only
`1.98.0-x86_64-unknown-linux-gnu (active, default)`; rust-cache's "Environment considered" listed one Rust version,
1.98.0, and the key `v0-rust-rust-Linux-x64-c134099d`. Pull requests do not save rust-cache, so the restore itself
can only show on `main`'s first run after the merge and the pull requests after it.

## Found while building

- With no build cache at all, `rust` takes about an hour (clippy, the tests, two Android targets and the host build
  from scratch). That now happens only when rust-cache's own key changes (a lockfile, a `Cargo.toml` or the pinned
  toolchain), not on every runner-image update; other changes to the core's inputs restore `main`'s build cache.
- Run 2's `instrumented` hit the known flake: `assertOffline` found the emulator online, and three tests then failed
  on `lateinit property root` (the pattern seen after PR 16). Run 1 passed with the same libraries; a re-run passed.

## Not checked

- That `main`'s next run saves a cache this key restores, and that a later pull request restores it: needs runs
  after the merge.

## Way back

Revert the merge. The old cache key comes back; the next run on `main` saves a cache under it again.
