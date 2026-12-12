# Build note: CI skips the core on docs-only pull requests (TR-041)

Branch `chore/ci-docs-skip`, from `main` (`571d349`). Built 2026-12-13. Merged as [PR 30](https://github.com/Mrunal-Shah7/whatsapp-expressive/pull/30) (merge `de9b659`, 2026-12-13).

## Problem

PR 29 changed only documents (the record of PR 28's merge), yet its `rust` job rebuilt the core for about an hour and
`android` would have run the full Gradle checks after it. The owner asked for a pull request that changes only
documents to skip them.

## Cause

- The `rust` job ran on every pull request; it skips the build only on a cache hit. Its key covers `rust/**`, so PR 28
  (which changed `rust/`) gave `main` a new key.
- PR 28's own run saved the core under that key, but a pull request's cache is readable only by that pull request.
  `main`'s run for the merge was still building when PR 29 opened, so PR 29 found no entry and built the core itself.
- `android` needed only `rust` and had no filter, so it ran on every pull request too.

## Change

- **CI** (`.github/workflows/ci.yml`):
  - `changes` gains a `code` output. On a pull request it is `false` when the list of changed files is not empty and
    every file is under `docs/` or ends in `.md`; otherwise `true`. A push to `main` is always `true`, so
    `main` keeps building and saving the core that releases use (`release.yml` takes `main`'s CI artifacts).
  - `rust` and `android` now need `changes` and run only when `code` is `true`. `instrumented` and
    `release-build` need `rust`, so they are skipped with it (their own filters were already `false` for such a
    pull request).
  - `docs` and `changes` still run on every pull request. GitHub reports a skipped job as passing, so a required
    check is not left waiting.
- **Cost, once:** the `rust` job's own lines are part of the core's cache key (TR-037), so this pull request and
  `main`'s run after it rebuild the core once each.
- **Docs:** triage (TR-041), the platform review (CI), the index, the handover.

## How it was checked

- **The filter, locally** (`bash`, the same test as the step): documents only (`docs/…`, `CLAUDE.md`, an `.md`
  under `android/`, a design PNG under `docs/`) give `code=false`; a document with `rust/`, a document with
  `ci.yml`, the `core/zapfast` pointer, `scripts/check-docs.mjs` and an empty list give `code=true`. PR 29's real
  file list gives `false`; PR 28's gives `true`.
- **The workflow parses** (`yaml.safe_load`), and the key's `awk` still finds the `rust` job.
- `node scripts/check-docs.mjs`: `docs: no findings`. No local build: the change is CI-only.
- **CI:** this pull request changes `ci.yml`, so it runs every job (`code=true`); the skip itself shows on the next
  docs-only pull request.

## Found while building

- Nothing.

## Not checked

- A docs-only pull request skipping `rust` and `android` on GitHub: the first one after the merge shows it (the
  record of this merge is one).
- Whether branch protection lists required checks: none are set as far as this change knows; a skipped job passes
  either way.

## Way back

Revert the merge. Every pull request runs `rust` and `android` again; the first run after the revert rebuilds the
core once, since the `rust` job's lines change back.
