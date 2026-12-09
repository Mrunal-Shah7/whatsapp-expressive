# Build note: CI's build cache keys only on the pinned Rust (TR-034)

Branch `fix/ci-rust-cache-key`, from `main` (`cd0d497`). Built 2026-12-09.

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
- **CI runs:** see "Timings".

## Timings

_Filled from this branch's CI runs._

## Found while building

- Nothing yet.

## Not checked

- That `main`'s next run saves a cache this key restores, and that a later pull request restores it: needs runs
  after the merge.

## Way back

Revert the merge. The old cache key comes back; the next run on `main` saves a cache under it again.
