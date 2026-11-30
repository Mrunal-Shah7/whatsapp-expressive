# Handover

_Where the work stopped and how to pick it up. Newest first; the next session reads "In progress" and the top
entry before anything else. This file keeps the latest five entries; older ones are in
[handover-archive.md](handover-archive.md)._

## In progress

_One line per open branch: `` `branch` `` (TR-nnn, change NNN): what is left. Added when the branch is cut,
removed after it merges._

- `feature/core-fork` (TR-024, change 003): build-order item 2, the core fork. Left: merge this pull request (fork PRs Mrunal-Shah7/zapfast#1 and #2 merged; the submodule pins `a554246`).

## 2026-11-30 - toolchain on D:, GitHub remote, and the repository scaffold (TR-021, TR-002, PR 1, PR 2)

- **Done:** toolchain installed on D: (TR-021; system map, "This machine"). Remote
  `Mrunal-Shah7/whatsapp-expressive` and fork name `Mrunal-Shah7/zapfast` written into the PRD, TRD and docs.
  PR 1 (cycle setup) merged. The scaffold (build-order item 1, [change 001](changes/001-scaffold/build.md)) built,
  reviewed by the `reviewer` agent (2 Important, 5 Nits, fixed), CI green on its first run, merged as PR 2. compileSdk
  is 37.1 (TRD T-18). `CLAUDE.md` now lists the real commands.
- **Left for the owner:** whether TRD §9.2 and §11.1 should say `test` instead of `testDebugUnitTest` (build note,
  "Departure from the TRD"); the repository is public while PRD D-06 says private; your uncommitted
  `.claude/settings.json` change (the `git push` rule); `LW-003` core fork, `LW-004` release keystore; redraw the
  Settings and Appearance PNGs.
- **Next:** build-order item 2, the core fork `android-core` (full path: intent, spec, plan). It needs `LW-003` (the
  fork `Mrunal-Shah7/zapfast` with branch `android-core`).
- **Still running:** nothing (the emulator was shut down).
- **Settings changed and not put back:** on purpose: `D:\AppData\Gradle\gradle.properties` points Gradle at JDK 21;
  Gradle 9.9.3 unpacked to `D:\ProgramData\gradle-9.9.3`. Download leftovers in `D:\ProgramData\_downloads` (JDK zip,
  two Gradle zips) can be deleted.
- **Slowed down by:**
  - PowerShell 5.1's downloader stalled and misread a checksum as bytes; `curl` and `sha256sum` in Git Bash worked.
    Not likely to repeat (tools are installed now).
  - `testDebugUnitTest` silently skips JVM modules; the commands in `CLAUDE.md` now say `test`.
  - Two `adb` copies (scrcpy's and the SDK's) kept restarting each other; `docs/testing.md` now says to use the SDK's.
  - Gradle's cache inside `build-logic/.gradle/` was committed once (caught in review, removed before the push);
    `.gitignore` now ignores `.gradle/` at any depth.

## 2026-11-29 - set up the development cycle for a new project (TR-001)

- **Done:** new-project setup from the PRD, TRD and design package. Filled in `CLAUDE.md`, `docs/system-map.md`,
  `docs/testing.md`, `REVIEW.md` (generated paths), the index `docs/README.md` (product documents, the 31-item
  build order, questions, later work `LW-001` to `LW-006`), ten system reviews (`docs/system-review/01` to `10`,
  purpose and plan only) and `docs/triage.md` (TR-001 to TR-020). Renamed branch `master` to `main`; moved
  `design/` to `docs/design/` with `git mv` (staged). EGM reviews of the PRD and the TRD (reports in `docs/egm/`,
  git-ignored); the owner approved and Claude applied PRD fixes F1–F15 and TRD fixes F1–F20 (both now v1.0.1).
  Nothing committed.
- **Also done:** the owner answered all 18 setup questions (TR-003 to TR-020, now closed). The answers are written
  into the PRD and TRD (both v1.0.2, with changelog lines) and into DESIGN.md §11 and §14.
- **Left for the owner:** whether to commit this setup; redraw the Settings and Appearance PNGs, which predate the
  answers (DESIGN.md §14); `LW-002` protect `main`, `LW-003` core fork, `LW-004` release keystore. (`LW-001`, the toolchain, was
  done later the same day: TR-021.)
- **Next:** the scaffold, build-order item 1 (TR-002, light path); the toolchain it needs is installed (TR-021). It
  follows the full TRD §3 module layout, adds the `.gitattributes` (`*.sh text eol=lf`)
  that TRD §9.1 names, git-ignores the generated bindings and `.so` files, and sets compileSdk (TRD T-18
  [DECIDE@M0]). Then build-order item 2, the core fork.
- **Still running:** nothing.
- **Settings changed and not put back:** on purpose, to keep tools off C: (TR-021): the user variable
  `ANDROID_AVD_HOME` = `D:\AppData\Android\avd`; the AVD's `disk.dataPartition.path=<temp>` line removed. Renaming
  `master` to `main` was the owner's choice.
- **Slowed down by:**
  - Inline scripts in the Bash tool broke twice: a heredoc on apostrophes, then `node -e` on backticks, which the
    shell ran as commands (all failed harmlessly). Rule added to `CLAUDE.md`, "Things Claude gets wrong".
  - The kit's templates use CRLF line endings, so scripted replacements that matched LF failed. Not likely to
    repeat: it only bites scripted edits of the templates during setup.
  - EGM on two long product documents took most of the session (13 reviewer runs, about 290 raw findings). Worth
    knowing when planning the next review; not a rule.

<!--
Entry format. Copy it above the newest entry at the end of every session.

## YYYY-MM-DD - what the session was about (TR-nnn, PR n)

- **Done:** what changed and where it is written (change folder, pull request).
- **Left for the owner:** decisions, approvals, things only the owner can run.
- **Next:** the first thing the next session should do.
- **Still running:** servers, watchers, background jobs, or "nothing".
- **Settings changed and not put back:** or "none".
- **Slowed down by:**
  - what cost time (a missing tool, a wrong assumption, a step that had to be rediscovered), and where the rule
    that prevents it now lives (CLAUDE.md section, docs/testing.md), or "not likely to repeat".
-->
