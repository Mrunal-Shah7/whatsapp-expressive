# Build note: corrections from the first drift check (TR-023)

Branch `chore/drift-check-fixes`, from `main`. Built 2026-11-30. Merged as PR 4 (merge `6daec6c`).

## Problem

The docs check asked for a first drift check once code was merged (PR 2). The drift report
(`docs/drift/2026-11-30_DRIFT_REPORT.md`, git-ignored) found four places where the system reviews no longer
matched the code.

## Cause

The reviews were written while the scaffold was built and missed details: one module said "empty" that is not,
one rule said "set once" that is set twice, and some tooling and an already-enforced privacy rule were not
described where a reader would look.

## Change

- **Docs only; no code changed.** The owner approved the corrections before they were made.
  - `docs/system-review/10-platform.md`: `core:model` is not empty (19 empty modules, not 20); `benchmark` repeats
    the SDK levels outside `ZapFastSdk`; new lines for Spotless/ktlint, detekt and its config, the JDK 21 daemon
    file, and the placeholder `bridge_version()`.
  - `docs/system-review/09-settings-privacy-and-security.md`: "Rules it enforces" names the backup exclusion that
    the app manifest already enforces (PRD F-SEC-1).
  - `docs/system-review/README.md`: the module folders exist, so "Planned:" is gone.
  - `docs/README.md`: the drift check's row; this change folder. `docs/triage.md`: TR-023.
  - `docs/handover.md`: "In progress" drops the merged `chore/record-scaffold-merge` and names this branch.

## How it was checked

- **Drift report:** each statement in the ten module reviews compared with the tracked files under `android/`,
  `rust/`, `scripts/` and `.github/workflows/` at `main` 4d97cb2: module plugins and dependencies listed from every
  `build.gradle.kts`, versions from `libs.versions.toml`, the NDK pin in `build-core.sh` and `ci.yml`, the manifest
  and `data_extraction_rules.xml`. Modules 01–08: no drift. 09: one. 10: three.
- **Commands:** `node scripts/check-docs.mjs`: `docs: no findings` (before the change it warned "no drift check yet,
  and code has been merged"). No code changed, so the build, lint and tests were not rerun locally; CI runs them
  on the pull request.
- **Hands-on:** none applies (docs only).
- **Run log:** none.

## Found while building

- Nothing beyond the four divergences.

## Not checked

- `benchmark` still repeats the SDK levels instead of reading `ZapFastSdk`; this change describes it, and moving it
  into build-logic would be a code change for later (it matters once item 30 adds benchmarks).

## Way back

Revert the merge commit; only documents change.
