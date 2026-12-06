# Intent: releases the phones can install and update

**Status:** Accepted (owner, 2026-12-06)
**Triage:** [TR-031](../../triage.md) · **Raised by:** Owner · **Written:** 2026-12-06 by Claude, with the owner
**From:** [PRD §6](../../../PRD.md#6-locked-decisions-decision-log) D-13, D-15, D-02; [PRD §13](../../../PRD.md#13-milestones-and-release-plan); [PRD §12](../../../PRD.md#12-non-functional-requirements) NFR-8; [PRD §14](../../../PRD.md#14-v10-acceptance-criteria) item 5; [PRD §15](../../../PRD.md#15-risks-and-mitigations) R-10; TRD §9.3, §11.1 item 5, §11.2, §11.3; `LW-004`; [platform review](../../system-review/10-platform.md), Problems #2
**Build order:** 8

## Problem

ZapFast cannot reach the owner's phones except as a debug build installed by hand from this computer. The PRD
decided how it should get there:

> D-13: **GitHub Releases + Obtainium**, signed APK built by CI on tag

and wants pre-releases early: "Pre-releases are tagged `v0.<milestone>.<n>` … and published as GitHub pre-releases so
Obtainium can track them" (PRD §13). The build order brought this item forward so that pre-releases can be installed
from M1.

Today none of it exists:

- There is no release build. The only APK is the debug one, 159 MB: two unstripped core libraries, `libc++_shared.so`
  twice, and JNA's native libraries for six ABIs, mips and armeabi among them (platform review, Problems #2). NFR-8
  wants the release arm64 APK at 45 MB or less, and TRD §11.1 item 5 gives this item the CI size check.
- Nothing builds on a tag, signs, writes checksums or publishes a release; `.github/workflows/` has only `ci.yml`.
- The app's version is fixed at `0.1.0`, code 1, so a newer build would not install as an update of an older one.
- There is no release key (`LW-004`, open since 2026-11-29). The key is permanent in practice: an APK signed with
  another key cannot update the installed app, and uninstalling loses the link and the local archive (PRD R-10).
- The phones have no way to hear about a new build.

## Proposed outcome

When the owner pushes a version tag, CI builds a signed arm64 release APK, writes its SHA-256 checksum, and publishes
both as a GitHub release (a pre-release while the version is `0.x`). Obtainium on the owner's phones sees the release,
offers the update, and installs it over the previous version, keeping the link and the archive.

How the owner would notice:

- A release with `zapfast-<version>-arm64-v8a.apk` and `SHA256SUMS` appears on the repository's Releases page some
  minutes after a tag is pushed, and the checksum matches the file.
- Obtainium, set up once per phone, shows ZapFast with its version and offers each new pre-release.
- Installing the next release over the previous one keeps the app linked, with its chats.
- The release APK is small enough for NFR-8, and CI says so on every change, not only at release time.
- The owner has written steps for making the release key, keeping it in two offline places, and putting it into CI,
  and does those steps themselves.

## Affected users and systems

- **Users:** the owner, installing and updating ZapFast on the OnePlus Nord CE 4 and the Moto Edge 40 Neo.
- **Modules:** 10 Platform (the build, CI and the release pipeline). Nothing the app does on screen changes, except
  that the version it reports comes from the tag.
- **Outside systems:** GitHub (Actions, Releases, repository secrets); Obtainium on each phone; Android's package
  manager (signature and version checks on update).

## Constraints

- arm64-v8a only in release APKs (D-15); the application ID never changes (D-02).
- Releases need the owner's go-ahead each time: only the owner pushes `v*` tags. Building this item pushes no tag;
  a dry run without the real key, on a branch, is allowed (`CLAUDE.md`, Safety).
- The release keystore and the CI secrets are the owner's to create and set; Claude prepares the steps and stops.
  Nothing about the key goes into the repository, the docs, logs or screenshots.
- No real WhatsApp traffic in CI (TRD §10): building and signing a release starts nothing.
- Rust builds only in Linux CI or WSL2 (D-24).
- A release is irreversible in practice: Android refuses a lower version over a higher one without an uninstall, and
  the uninstall loses the archive (`LW-005`, system map, "How it deploys").
- The release build must still work: R8 must not strip what the bridge needs at run time (TRD §9.3 keep rules).

## Open questions

1. **The repository is public.** PRD D-06 says private, and TRD §11.2 assumes it (a read-only token in Obtainium;
   `mapping.txt` attached to the release "private repo"). With a public repository every release, its APK and its
   `mapping.txt` are public to anyone. Keep it public, make it private before the first release, or publish
   differently (for example without `mapping.txt`)?
   **Answer (owner, 2026-12-06):** the repository stays public.
2. **The release key.** `LW-004`: RSA 4096, 30 years, two offline copies (TRD §11.3). Who makes it and when: does the
   first pre-release wait for it, or is the pipeline merged first and proven with a throwaway key on a branch?
   **Answer (owner, 2026-12-06):** the owner adds the real key afterwards; the pipeline is proven without it first.
3. **Version numbers.** TRD §9.3: `versionName` from the tag, `versionCode = MAJOR*10000 + MINOR*100 + PATCH`.
   Pre-release tags such as `v0.1.0-rc1`, if any, need a rule; and what the build between tags (debug, CI) calls
   itself.
   **Answer (owner, 2026-12-06):** tags are `vMAJOR.MINOR.PATCH` only, such as `v0.0.1` or `v1.1.0`.
4. **The size limit.** NFR-8 is 45 MB. If the first release build is larger, does the item stop there, or ship with
   the check reporting only until item 30 (hardening)?
   **Answer (owner, 2026-12-06):** report only; the check does not fail the build.
5. **What a release must prove before it is published.** CI's tests on the tagged commit, a smoke test of the
   release APK on the emulator (it starts and the core loads, offline), or only the build?
   **Answer (owner, 2026-12-06):** CI's checks and a start-up check of the release APK.
6. **The first release.** Which tag (PRD §13 says `v0.<milestone>.<n>`; we are in M1, so `v0.1.0`?), and whether it
   is cut as part of this item or later, once item 6 or 7 gives it something to show.
   **Answer (owner, 2026-12-06):** "Yes, proceed in this release number until we reach the final step after which, we can release 1.1.0": the first release is `v0.1.0`, releases stay on `0.x` until the last build-order step, then `1.1.0`.

## Revisions

None.
