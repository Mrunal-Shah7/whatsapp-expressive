# Build note: CI keeps the built core when another job changes (TR-037)

Branch `chore/ci-pr-core-cache`, from `main` (`f01231a`, then `80ece6c` merged in). Built 2026-12-12. Merged as [PR 25](https://github.com/Mrunal-Shah7/whatsapp-expressive/pull/25) (merge `d53ba70`, 2026-12-12). It also records
PR 24's merge (TR-036, change 013).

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
- **Docs:** triage (TR-037), the platform review (CI), the index, the handover; PR 24's merge recorded (TR-036 in
  triage, the index, 013's build note).

## Cache storage and eviction

Seen on the repository's cache page on 2026-12-12: 10.27 GB used of the 10 GB limit, 36 entries. `rust-cache` is one
5.7 GB entry (`main`); Gradle's (`gradle/actions/setup-gradle`, saved from `main` only, read-only on pull requests)
total about 2.8 GB over several generations; a `core-artifacts` entry is 32 MB.

- GitHub evicts the least recently used entries once the total passes 10 GB and deletes any entry unused for 7 days. A
  pull request's `core-artifacts` entries cost 32 MB each and age out on their own.
- `rust-cache` is restored only when the core has to be rebuilt, so between such builds it can become the least
  recently used large entry and be evicted. **This change lets that happen, on purpose.** What it costs: one rebuild
  that starts cold, about an hour instead of about 25 minutes (PR 21's first run: 59 min cold; PR 23's: 17 min warm,
  plus the Android build), after which `main`'s next run saves a fresh entry. When it can happen: only on a change to
  the core's inputs (`rust/`, the core's commit, `build-core.sh` or the `rust` job), which after this change no longer
  includes edits to other jobs, so cold rebuilds stay rare.
- Why not keep it alive by deleting other entries from CI: the other large entries are Gradle's, and
  `gradle/actions/setup-gradle` stores its Gradle home as one entry that refers to several content-keyed entries
  (`gradle-dependencies-…`, `gradle-transforms-…`); deleting them by name from a workflow could break the current
  restore, and the cleanup job would need `actions: write`, a wider token than CI holds today (`contents: read`). The
  superseded `core-artifacts` entries are 32 MB each, too small to matter.
- If cold rebuilds turn out frequent, the next step is a smaller `rust-cache` (for example leaving out the x86_64
  target, which only the emulator needs), as its own change.

## How it was checked

- **The key, locally** (`bash`, on `ci.yml` with CRLF removed, as CI checks it out): the `rust` job's hash is the same
  for `ci.yml` at `2dc1481` (PR 21), `6b7fb10` (PR 22) and `f01231a` (PR 23), so PR 23 and the `main` runs after it would
  have reused the core. Editing another job (`api-level: 35` to `36`) keeps the hash; editing the `rust` job's
  `NDK_VERSION` changes it; renaming the job yields an empty section, which the step refuses.
- **Commands:** `node scripts/check-docs.mjs`: `docs: no findings`. No local build: the change is CI-only.
- **CI runs:** see "Timings".

## Timings

| Run | `rust` | Whole run |
|---|---|---|
| PR 25, run 1 (`770f83f`): new key prefix, so the core was rebuilt and saved under `core-artifacts-v2-…` | 43 min 07 s | 45 min 52 s, all six jobs green |
| PR 25, run 2 (`e036822`, docs only): the pull request's own `v2` entry | 19 s | about 4 min; `android` green, emulator jobs then cancelled by the next push |

Run 2's log: "Cache restored from key: core-artifacts-v2-28b0c8e…-e796a9f…-ba0e389594c259ad". The last part is the `rust`
job's hash, the same value as the local check computed for this `ci.yml` (`ba0e389594c259ad`), so CI and the check
hash the job alike.

After the merge, `main`'s first run builds the core once (about 45 minutes): `main` cannot read a pull request's
caches. It then saves the `v2` entry that later pull requests restore.

## Found while building

- Nothing yet.

## Not checked

- A pull request that moves the core, pushes again and reuses its own entry: no such pull request was made here.

## Way back

Revert the merge. Keys go back to `core-artifacts-v1-…`, which hash the whole workflow; the first run after the
revert rebuilds the core once.
