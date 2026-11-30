# Intent: the ZapFast core builds for Android, in our fork

**Status:** Accepted (owner, 2026-11-30)
**Triage:** [TR-024](../../triage.md) · **Raised by:** owner · **Written:** 2026-11-30 by Claude, with the owner
**From:** [PRD D-05, D-06](../../../PRD.md#6-locked-decisions-decision-log), [PRD §13 M0](../../../PRD.md#13-milestones-and-release-plan), [PRD R-2, R-4](../../../PRD.md#15-risks-and-mitigations), TRD T-01, §4 (the `android-core` patch set), §15 TR-1 to TR-3 and the M0 done list
**Build order:** 2

<!-- Status becomes: Accepted (owner, YYYY-MM-DD) | Rejected (owner, date): reason | Superseded by change NNN.
     Why and for whom. No solution design, no file names. -->

## Problem

ZapFast for Android reuses the open-source ZapFast desktop client's Rust core for everything WhatsApp: protocol,
encryption, the encrypted archive, media and calls (PRD D-05). Today that core cannot be built for an Android phone.
Upstream ships it as one desktop program: its library always compiles the desktop window, tray, file dialogs,
clipboard, camera and audio-device code with it, and it has no way to leave them out. Seen on 2026-11-30 in our
fork of upstream `main`: the crate has a single optional feature (sample data for screenshots), the library
declares 63 modules unconditionally (the UI and app among them), and it depends on the desktop windowing stack and
about twenty desktop-integration crates (TRD §4.1 lists the couplings).

Until the core builds for Android, nothing past the scaffold can start: the bridge (item 3), onboarding and
linking (item 6) and every feature after them stand on it (PRD §13, M0).

## Proposed outcome

- The owner's fork of ZapFast (`Mrunal-Shah7/zapfast`) has an `android-core` branch, started from current upstream
  `main`, on which the core compiles for 64-bit ARM Android phones (and for the x86_64 emulator) without any
  desktop UI or desktop-integration code (PRD D-06, TRD T-01).
- The desktop build of that same branch still builds and behaves as before, so the monthly rebase onto upstream
  stays cheap (PRD G-6, NFR-12; TRD §4.2, §4.5).
- The changes to upstream code are few, small and clearly separated, so each monthly rebase is a short job.
- The ZapFast for Android repository uses that branch as its core, and its CI shows on every pull request that the
  core still compiles for Android.
- The questions TRD §15 schedules for this spike are answered with evidence: whether the encrypted database and
  its crypto library cross-compile (TR-2), whether the desktop split is clean (TR-1), and whether the video codec
  builds for Android (TR-3).

Someone would notice it by: the core's Android build and the desktop build both passing on the fork, and our CI's
check passing on the pull request that brings the core in.

## Affected users and systems

- **Users:** the owner, as developer; no user-visible behaviour changes in the app yet.
- **Modules:** [10 Platform](../../system-review/10-platform.md).
- **Outside systems:** the fork `Mrunal-Shah7/zapfast` on GitHub (new `android-core` branch; changes reach it by
  pull request inside the fork, with CI, merged when green); upstream `crmne/zapfast` (read only, nothing is
  proposed upstream, PRD D-01); GitHub Actions for both repositories.

## Constraints

- Nothing goes upstream for now (PRD D-01, TR-017). Fixes stay as separate commits in the fork.
- No behaviour change to the core's protocol, archive or worker logic (TRD §4.2). The desktop app built from the
  branch must keep working.
- Rust builds happen in WSL2 or Linux CI only, never native Windows (PRD D-24, TRD T-17).
- Rust 1.98.0 (upstream's pin); the pinned NDK r30 (`scripts/build-core.sh`); both Android targets.
- Release APKs are arm64 only (PRD D-15); x86_64 is for the emulator and CI (TRD T-16).
- If the video codec will not build for Android here, video encoding goes behind its own switch so the rest of the
  core still builds, and making it work becomes its own triage item before video calls (build-order item 26). Video
  calls stay P0 (owner, 2026-11-30).
- The base is current upstream `main` (`3f16d3f` on 2026-11-30), not the v0.21.3 tag the TRD names (owner,
  2026-11-30).

## Open questions

1. Exactly which modules and which commands leave the Android build: TRD §4.2 lists them with `[VERIFY@M0]`; the
   spike settles the list.
2. Which of the four seams TRD §4.2 names (waker, call audio, camera, credential store) are needed; a review
   suggested the credential store and camera may not need one.
3. Whether the encrypted database, the crypto library and the call engine's other native parts cross-compile with
   the pinned NDK, or need a fallback (TRD TR-2).
4. How the fork's own CI checks both the desktop build and the Android build, and what it costs per run.
5. Which `[VERIFY@M0]` items in the TRD this change can close, and which belong to item 3 (the bridge).

## Revisions

None.
