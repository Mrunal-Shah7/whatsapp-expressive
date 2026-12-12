# Build note: CI keeps the built core when another job changes (TR-037)

Branch `chore/ci-pr-core-cache`, from `main` (`f01231a`). Built 2026-12-12.

## Problem

The owner asked CI to save the built core (`core-artifacts`: the jniLibs and the UniFFI bindings) from pull request
runs too, so a second push or a re-run on a pull request reuses it instead of rebuilding for about an hour. PR 18 paid
that three times: runs 50 (51 min), 59 (45 min in `rust`) and 65 (47 min).

## Cause

Pull request runs already saved the core: `actions/cache/save` in the `rust` job is not limited to `main` (change 010),
and PR 19's second push reused its own pull request's cache in 11 s. The rebuilds came from the cache key, which
hashed the whole of `.github/workflows/ci.yml`:

- Between PR 18's runs 59 and 65 nothing the core is built from changed (`git diff 9cd940e 704effe` on `rust/`,
  `core/`, `scripts/build-core.sh` and `ci.yml` is empty; the core commit is `28b0c8e` in both), yet run 65 found no
  cache.
- A pull request runs on its merge with `main`. In between, PR 21 had changed `main`'s `ci.yml`, so the merge's
  `ci.yml`, and with it the key, changed. PR 23, which changed only the `instrumented` job, also rebuilt the core, and so
  did `main` after it.

GitHub's cache scoping (checked against its documentation's rules and this repository's runs): a run reads caches from
its own branch (a pull request's merge ref) and from the base branch; `main` reads only its own; nothing reads another
pull request's.

## Change

- **CI** (`.github/workflows/ci.yml`, `rust` job, "Work out the core's cache key"): the key hashes the core's commit,
  `rust/**`, `scripts/build-core.sh` and only the `rust` job's own lines of the workflow, from `  rust:` to the next job
  (`awk`); the prefix moves to `core-artifacts-v2`. A change to any other job, on the pull request or on `main`, keeps
  the core. If the job cannot be found (renamed), the step fails instead of hashing nothing.
- Restore-or-build stays exact: the key still covers everything the core is built from and the job's own steps (the
  toolchain, NDK version, build commands and checks are all inside the job), and an entry is still saved only after
  fmt, clippy, the tests and the build passed. `Swatinem/rust-cache` still saves only from `main`.
- **Docs:** triage (TR-037), the platform review (CI), the index, the handover.

## Cache storage and eviction

Seen on the repository's cache page on 2026-12-12: 10.27 GB used of the 10 GB limit, 36 entries. `rust-cache` is one
5.7 GB entry (`main`); Gradle's (`gradle/actions/setup-gradle`, saved from `main` only, read-only on pull requests)
total about 2.8 GB over several generations; a `core-artifacts` entry is 32 MB.

- GitHub evicts the least recently used entries once the total passes 10 GB and deletes any entry unused for 7 days. A
  pull request's `core-artifacts` entries cost 32 MB each and age out on their own.
- The risk is `rust-cache`: it is restored only when the core has to be rebuilt, so between such builds it is the
  least recently used large entry and may be evicted. The next rebuild then starts cold (about an hour) and `main`'s
  run after it saves a fresh one. Not changed here: shrinking it (for example by not caching the x86_64 target) or
  pruning Gradle's older generations would be a separate change.

## How it was checked

- **The key, locally** (`bash`, on `ci.yml` with CRLF removed, as CI checks it out): the `rust` job's hash is the same
  for `ci.yml` at `2dc1481` (PR 21), `6b7fb10` (PR 22) and `f01231a` (PR 23), so PR 23 and the `main` runs after it would
  have reused the core. Editing another job (`api-level: 35` to `36`) keeps the hash; editing the `rust` job's
  `NDK_VERSION` changes it; renaming the job yields an empty section, which the step refuses.
- **Commands:** `node scripts/check-docs.mjs`: `docs: no findings`. No local build: the change is CI-only.
- **CI runs:** see "Timings".

## Timings

_Filled from this branch's CI runs._

## Found while building

- Nothing yet.

## Not checked

- A pull request that moves the core, pushes again and reuses its own entry: no such pull request was made here.

## Way back

Revert the merge. Keys go back to `core-artifacts-v1-…`, which hash the whole workflow; the first run after the
revert rebuilds the core once.
