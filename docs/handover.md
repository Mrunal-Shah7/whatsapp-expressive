# Handover

_Where the work stopped and how to pick it up. Newest first; the next session reads "In progress" and the top
entry before anything else. This file keeps the latest five entries; older ones are in
[handover-archive.md](handover-archive.md)._

## In progress

_One line per open branch: `` `branch` `` (TR-nnn, change NNN): what is left. Added when the branch is cut,
removed after it merges._

- `chore/setup-cycle` (TR-001, TR-021): the cycle set-up, the amended PRD, TRD and DESIGN.md, and the toolchain
  notes; pushed to `Mrunal-Shah7/whatsapp-expressive`. Left: the owner opens and merges its pull request into `main`.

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
