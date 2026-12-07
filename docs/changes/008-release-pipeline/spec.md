# Spec: releases the phones can install and update

**Status:** Accepted (owner, 2026-12-06)
**Triage:** [TR-031](../../triage.md) · **Intent:** [intent.md](intent.md) · **Written:** 2026-12-06
**From:** [PRD §6](../../../PRD.md#6-locked-decisions-decision-log) D-02, D-06, D-13, D-15; [PRD §12](../../../PRD.md#12-non-functional-requirements) NFR-8; [PRD §13](../../../PRD.md#13-milestones-and-release-plan); [PRD §14](../../../PRD.md#14-v10-acceptance-criteria) item 5; [PRD §15](../../../PRD.md#15-risks-and-mitigations) R-10 · [TRD](../../../TRD.md) §9.3, §10, §11.1 item 5, §11.2, §11.3 · [build order](../../README.md#build-order) item 8 · [Later work](../../README.md#later-work-agreed-not-scheduled) `LW-002`, `LW-004`, `LW-005` · [spec 005](../005-design-system/spec.md#questions-for-the-owner), question 3 (the launcher icon)
**Modules:** [10 Platform](../../system-review/10-platform.md)
**EGM review:** spec 2026-12-06: 2 blocker, 44 major, 49 nit; 18 fixed, 0 contested, 2 escalated, 1 declined (21 consolidated items; escalations are questions 2 and 4, the approval part of item C-5 is question 3)

<!-- Status becomes: Accepted (owner, YYYY-MM-DD) | Superseded by change NNN.
     EGM review becomes the result line written by the egm-gate skill, or: skipped (role, YYYY-MM-DD): reason.
     It must be one of those two before the status is Accepted.
     Behaviour as a user or caller sees it. How to build it belongs in plan.md. -->

## Summary

Pushing a tag such as `v0.1.0` makes GitHub build a signed arm64 release APK, start that same APK on an offline
emulator, and publish it with its SHA-256 checksum as a GitHub release (a pre-release while the version is `0.x`).
Obtainium on the owner's phones follows the repository's releases and installs each new one over the last. Until the
owner has made the release key, the same build runs on every pull request that touches the app or the build, signed
with a single-use key, so everything except the real key and the publishing step is rehearsed before the first tag.
The app also gets its launcher icon.

## Words used here

- **The core:** the Rust WhatsApp client inside the app (a native library); **the bridge:** the layer the app talks to
  it through. **The link:** the app's registration as a linked device of the owner's WhatsApp account. **The
  archive:** the encrypted message store on the phone, whose key the **Android Keystore key** guards. Uninstalling the
  app deletes the link, the archive and that Keystore key. More in the [system map](../../system-map.md).
- **The phones:** the owner's OnePlus Nord CE 4 (the reference device for hands-on checks) and Moto Edge 40 Neo
  (PRD §14).
- **A release tag:** a git tag `vMAJOR.MINOR.PATCH` (owner, 2026-12-06). Each part is a plain number: digits with no
  leading zero, except `0` itself. MINOR and PATCH are 0 to 99, because they share the version code. Tags are written
  with `v` (`v1.1.0`), versions without (`1.1.0`).
- **The release key:** the keystore file that signs every release, made once by the owner (TRD §11.3, `LW-004`). It is
  not the Android Keystore key above. Its four secrets are `ZAPFAST_KEYSTORE_B64`, `ZAPFAST_KEYSTORE_PASSWORD`,
  `ZAPFAST_KEY_ALIAS` and `ZAPFAST_KEY_PASSWORD` (TRD §11.2).
- **A single-use key:** a key made inside one CI run for that run, then gone with the run.
- **The release build:** the build of the arm64 release APK, signed, with its checksum, size line and release notes,
  followed by the start-up check. It runs in CI with a single-use key and in the release workflow with the release key.
- **The start-up check:** install the signed arm64 APK on CI's emulator with no network, open it, and see the core
  start and the link screen draw with no crash.
- **The release workflow:** the GitHub Actions workflow a pushed release tag starts (TRD §11.2).
- **Obtainium:** an Android app that installs and updates apps from their GitHub releases.
- **Items** are rows of the [build order](../../README.md#build-order): item 28 is Settings and About, item 30
  hardening.
- **MB:** 1,000,000 bytes.

## What was found before writing this (2026-12-06)

- `android/app/build.gradle.kts` fixes `versionCode = 1`, `versionName = "0.1.0"`; there is no release signing, no R8
  configuration, no ABI filter and no launcher icon (lint warns `MissingApplicationIcon`). The only workflow is
  `ci.yml`.
- The arm64 core library is already stripped by the Rust release profile: `libzapfast_ffi.so` is 32.1 MB and the
  NDK's `libc++_shared.so` 9.5 MB beside it (local build, 2026-12-01): 41.6 of NFR-8's 45 MB, leaving 3.4 MB for the
  code, resources and JNA's arm64 library. The owner chose to report the size, not fail on it (intent, question 4).
- The debug APK (159 MB) carries both ABIs and JNA's native libraries for six ABIs (platform review, Problems #2).
- The repository is public (GitHub answers without signing in), and stays public (owner, 2026-12-06). Releases can be
  downloaded by anyone, and Obtainium needs no token.
- `main` is not protected: GitHub reports `"protected": false` (`LW-002`, open).
- CI's emulator image (API 35, `google_apis`, x86_64) runs arm64 apps by translation: its `build.prop` lists
  `ro.system.product.cpu.abilist=x86_64,arm64-v8a` and `ro.dalvik.vm.native.bridge=libndk_translation.so` (the same
  image installed on this computer, read 2026-12-06).
- A non-debuggable build logs at Info; the bridge logs `core started` at Info under the tag `zapfast`
  (`rust/zapfast-ffi/src/core.rs:162`).
- CI's `rust` job takes about 80 minutes with a cold cache and 17 warm (handover, 2026-12-01).
- The owner assigned the launcher icon to this item (spec 005, question 3, 2026-12-02). DESIGN.md does not design one.

## What will change

- **A tag publishes a release.** Pushing a release tag starts the release workflow. Before building, it refuses the
  tag, publishes nothing and says why, when:
  - the tag is not a release tag;
  - its commit is not on `main`;
  - CI has not passed on `main` for exactly that commit (`CI has not passed on main for this commit`);
  - a published release with that tag already exists;
  - its version is not higher than every published release's (it could not install as an update);
  - the release key is not set up (`The release key is not set up: see docs/releasing.md`).

  Then it:
  1. runs the release build with the release key: arm64-v8a only, shrunk and obfuscated with R8, signed with APK
     signature schemes v2 and v3, then the start-up check on that exact APK;
  2. from the second release on, refuses if the APK's signing certificate differs from the previous release's APK
     (it could not install as an update): `The signing certificate differs from <previous tag>'s`;
  3. creates the release as a draft, uploads its files, checks the uploaded APK against `SHA256SUMS`, checks again
     that the tag is unreleased and its version the highest, and only then publishes it.
- **The release key is reachable only by release tags.** The four secrets live in a GitHub Environment named
  `release` that only `v*` tags may use. CI's runs, branches and pull requests cannot read them (Questions for the
  owner, 3, asks whether it also waits for the owner's approval).
- **Release runs never overlap.** They queue one at a time. A third tag pushed while one run works and one waits
  cancels the waiting run; the owner re-runs it.
- **A release is never visible without its APK and `SHA256SUMS`.** A run that fails before publishing leaves at most
  a draft, which the next run of that tag replaces.
- **What a release holds.** Title `ZapFast <version>`; a pre-release when MAJOR is 0, a normal release from `1.0.0`.
  Assets: `zapfast-<version>-arm64-v8a.apk`, `SHA256SUMS` (one line, `<sha256>  zapfast-<version>-arm64-v8a.apk`, the
  format `sha256sum -c` reads) and `zapfast-<version>-mapping.txt` (R8's map, to read obfuscated crash traces). The
  notes give GitHub's list of changes since the previous release (the first release says "First release"), the core's
  commit, the APK's size in MB, its SHA-256 and the signing certificate's SHA-256 fingerprint.
- **The version comes from the tag.** A build of tag `vA.B.C` has `versionName` `A.B.C` and `versionCode`
  `A*10000 + B*100 + C` (TRD §9.3): `v0.1.0` is 100, `v1.1.0` is 10100. `BuildConfig.CORE_COMMIT` holds the core
  submodule's commit (TRD §9.3). A build not made from a release tag (debug, CI) is proposed as `0.0.0-dev`, code 1
  (Questions for the owner, 1).
- **The release build in CI.** Pull requests that change anything under `android/`, `rust/`, `core/`, `scripts/`,
  `.github/workflows/` or `.gitmodules`, and every push to `main`, run the release build with a single-use key. The run
  keeps the APK, `SHA256SUMS`, the map and the notes the release would have (for `v0.1.0` and `v1.1.0` titles and
  flags) as its artifacts, and writes in its summary the APK's size and NFR-8's 45 MB, with `over the NFR-8 limit` when
  larger. Size never fails the run (owner, 2026-12-06). An R8 rule that breaks start-up fails the pull request that
  caused it.
- **The launcher icon.** The app gets an adaptive launcher icon with a monochrome layer for Android's themed icons;
  Obtainium and the launcher show it. Its look is the owner's (Questions for the owner, 2); lint no longer warns
  `MissingApplicationIcon`.
- **`docs/releasing.md`**, the owner's steps: make the release key once and keep it in two offline places (TRD
  §11.3); set up the `release` Environment and its four secrets; cut a release (tag, push, what to check on the release
  page, comparing the first release's fingerprint with the key); set up Obtainium on a phone (the repository's URL,
  "include pre-releases" on, APK filter `arm64-v8a\.apk$`); check a downloaded APK against `SHA256SUMS`; fix a wrong
  release forward with a higher version.

## What will not change

- **The application ID** stays `com.xenostar.zapfast` in every build (D-02); `ApplicationIdTest` still guards it.
- **Debug builds:** both ABIs, the debug key, R8 off; installing them from this computer works as today.
- **What the app does:** no screen, permission or behaviour changes beyond the launcher icon. Showing the version
  belongs to About (item 28).
- **No WhatsApp traffic in CI:** the start-up check runs on the emulator in airplane mode with Wi-Fi and data off, and
  fails before installing anything if the device has any active network, like the instrumented tests (TRD §10).
- **CI's other jobs** keep their checks.
- **No tag is pushed and no release published by this change.** The first release, `v0.1.0`, is the owner's to cut
  after the key exists (owner, 2026-12-06).

## Rules and edge cases

- **Only release tags publish.** `0.1.0` starts no run (no `v`). `v0.1`, `v0.1.0-rc1`, `v0.01.0` and `v0.100.0` are
  refused.
- **Only commits on `main` ship**, and only once CI passed for them there. A push that brings several commits gets
  one CI run, for its last commit; tagging an earlier commit of that push is refused, and the owner tags the last one.
- **The same tag twice:** a tag with a published release is refused; nothing is replaced. Re-running a failed run of
  an unpublished tag is allowed.
- **A refused tag** stays in the repository; the run says why and the owner deletes or moves it.
- **The first install on a phone** that has the debug build is refused by Android (different key); the debug app must
  be uninstalled first (Risks and limits).
- **Size over 45 MB:** reported, never a failure (owner, 2026-12-06).
- **No key material in logs or artifacts:** the key, its passwords and the keystore file are never printed or kept.
- **No secret is compiled into the app:** the release key signs the APK and is never an input of the build.

## Alternatives considered

- **Build on every push to `main` and publish automatically:** each merge would ship to the phones without the owner's
  go-ahead (`CLAUDE.md`, Safety).
- **Re-run all of CI in the release workflow:** 17 to 80 more minutes, and a second copy of CI to keep in step; the
  commit on `main` has already passed the same checks.
- **Start-up check on a separate x86_64 build:** a second R8 pass whose output may differ; the emulator runs the
  published arm64 APK itself by translation.
- **A hand-started dry-run workflow:** GitHub offers the manual start only for a workflow already on the default
  branch, so it could not rehearse anything before this change merges; the release build in CI does.
- **Commit the key's fingerprint and refuse any other:** one more owner step before `v0.1.0`, and it cannot catch a
  wrong key at the first release, which is recorded from that same key. Comparing with the previous release covers the
  later ones.
- **A tag ruleset limiting who may push `v*` tags:** Claude pushes with the owner's own credentials, so it would not
  stop a tag the owner did not mean; the Environment's approval (question 3) would.
- **A separate debug application ID** so debug and release live side by side: changes what D-02 and
  `ApplicationIdTest` guard, and makes a second linked device on the same phone, with its own connection and
  notifications. Not in this item (Questions for the owner, 4).
- **Build attestations, size growth per pull request:** not needed for one owner; `SHA256SUMS` and the APK signature
  cover the download.

## Risks and limits

- **The key is the app's identity.** Losing it means the next release cannot install as an update: uninstall, relink,
  and the local archive is gone (PRD R-10). Two offline copies (TRD §11.3); the repository never holds it.
- **No rollback.** Android does not install a lower version over a higher one without an uninstall; a bad release is
  fixed by a higher one (`LW-005`).
- **The start-up check runs under translation**, not on an arm64 processor. A fault only a real arm64 CPU shows would
  pass. The owner's first install on a phone is the real check (build.md, "Not checked").
- **R8 can break code reached only later** (a screen or command the start-up check does not open). Later items add
  their own release checks if needed.
- **`SHA256SUMS` sits beside the APK**: it shows a download is intact, not who made it. The APK's signature, and the
  certificate check from the second release on, show who made it.
- **Public releases.** Anyone can download the APK, its map and the checksums; the repository is public by the owner's
  choice (2026-12-06).
- **`main` is not protected** (`LW-002`): a direct push to `main` that passes CI could be tagged and shipped without a
  pull request.
- **Debug and release on one phone.** The two builds share the application ID and differ in key, so every switch on a
  phone (release to debug for a hands-on check, then back) needs an uninstall, which deletes the link, the archive and
  the Keystore key, and needs the owner's go-ahead each time (`CLAUDE.md`, Safety). Questions for the owner, 4.
- **CI time:** the release build adds an R8 build and an emulator start to pull requests that touch the app or the
  build; a release run takes the build and the start-up check, without the 17 to 80 minutes of a full CI.

## Acceptance criteria

| ID | When | Then | Checked by |
|---|---|---|---|
| AC-1 | This change's pull request runs CI | The release build passes; its artifacts hold `zapfast-0.0.0-dev-arm64-v8a.apk`, `SHA256SUMS`, the map and the would-be notes; no tag or release exists afterwards | The pull request's CI run, its artifacts; the Releases page |
| AC-2 | The release build's APK is inspected | Native libraries for `arm64-v8a` only; `apksigner verify --verbose` reports v2 and v3; its SHA-256 matches `SHA256SUMS` (`sha256sum -c`) | Steps in the release build, repeated by hand on the downloaded artifact |
| AC-3 | The start-up check runs on that APK, offline | The app opens, the link screen draws, `core started` appears, and no Java or native crash appears | The start-up check step in CI |
| AC-4 | The start-up check finds the device online | It fails before installing anything | A run of the step's guard with the network on, on the local emulator |
| AC-5 | R8 removes something the bridge needs (a keep rule taken out on purpose) | The start-up check fails | A one-time probe on a branch, recorded in build.md |
| AC-6 | Any CI run with the release build | Its summary shows the APK's size and the 45 MB limit, with `over the NFR-8 limit` if larger; the run does not fail on size | The pull request's CI summary |
| AC-7 | The version rule is given `v0.1.0`, `v1.1.0`, `v0.99.99` and no tag | 0.1.0 and 100; 1.1.0 and 10100; 0.99.99 and 9999; `0.0.0-dev` and 1; `BuildConfig.CORE_COMMIT` is the submodule's commit | Unit test of the version rule; `aapt2 dump badging` on the release build's APK |
| AC-8 | The tag check is given `v0.1`, `v0.1.0-rc1`, `v0.01.0`, `v0.100.0`, a version not above the last release, a tag that already has a release, a commit not on `main`, a commit without a passing CI run on `main`, and no release key | Each is refused with its reason, before any build | A test of the tag check, run in CI |
| AC-9 | The would-be notes and metadata for `v0.1.0` and `v1.1.0` are read | `ZapFast 0.1.0`, pre-release; `ZapFast 1.1.0`, not; the three asset names; size, SHA-256, core commit and fingerprint lines | The release build's artifact |
| AC-10 | The publishing step is given a certificate different from the previous release's | It refuses with `The signing certificate differs from <previous tag>'s` | A test of the certificate check with two single-use keys |
| AC-11 | Any release build log | No password, base64 of a key or keystore file appears | Read the pull request's release-build log |
| AC-12 | `docs/releasing.md` | Has sections for the key, the `release` Environment and secrets, cutting a release, the first release's fingerprint, Obtainium (with `arm64-v8a\.apk$`), checking `SHA256SUMS` and fixing forward, each with its exact command or setting | Review of this pull request |
| AC-13 | The launcher icon | Shows in the launcher on the emulator in light and dark, and as a themed icon; lint reports no `MissingApplicationIcon` | Screenshot on the emulator; lint output in build.md |
| AC-14 | The debug build after this change | Still has both ABIs and installs on the emulator; every command in [`CLAUDE.md`](../../../CLAUDE.md), "Commands" gives its healthy output (lint's now without the icon warning) | The checks in `CLAUDE.md`, shown in build.md |

Checked by the owner after this change, and not part of it: the first tag `v0.1.0` publishes a pre-release (the draft
and publish step, the Environment, the real key), Obtainium installs it, and the next one installs over it keeping the
link (build.md, "Not checked").

## Concerns

1. **PRD §13 names `v1.0.0`** as M8's exit, and §14 relies on it; the owner's answer (intent, question 6) names
   `1.1.0` as the first full release. PRD §13's `v0.<milestone>.<n>` scheme for pre-releases also gives way to `0.x`
   versions chosen by the owner. This spec follows the owner's answers; the PRD edit is the owner's (question 5).
2. **PRD D-06 says the repository is private.** TRD §11.2 relies on that (an Obtainium token, "private repo"). The
   owner keeps it public (question 5).
3. **TRD §11.1 item 5 says the size check fails** over 45 MB; the owner chose report only (intent, question 4).
   Whether item 30 makes it fail is item 30's. TRD §11.2 names the map `mapping.txt`; this spec versions its name
   (question 5).

## Questions for the owner

1. Should builds not made from a release tag (debug, CI) call themselves `0.0.0-dev`, version code 1? Recommended:
   yes. The name cannot be mistaken for a release. A release never installs over a debug build anyway, because the key
   differs; `v0.0.1` would share code 1, which is harmless for the same reason.
   **Answer (owner, 2026-12-06):** yes, `0.0.0-dev`, code 1, as recommended.
2. What should the launcher icon look like? Proposed: the welcome mark's nine-sided cookie shape (DESIGN §5.3,
   `Cookie9Sided`) in ZapFast green `#00A884` with a white bolt, and a monochrome layer for themed icons; you approve
   it from a screenshot. Or give a design.
   **Answer (owner, 2026-12-06):** as proposed: the nine-sided cookie in `#00A884` with a white bolt and a monochrome layer; approved from a screenshot.
3. Should the `release` Environment wait for your approval before each release run uses the key (GitHub's "required
   reviewers")? Recommended: yes; it is `CLAUDE.md`'s "go-ahead each time", enforced by GitHub, one click per release.
   **Answer (owner, 2026-12-06):** yes, the `release` Environment requires the owner's approval before each run.
4. Which phone runs what, given the debug/release clash (Risks and limits)? (a) Releases on the Moto, debug builds on
   the OnePlus and the emulator until v1; (b) one phone, uninstall and relink at each switch; (c) a separate debug
   application ID, in a later item. Recommended: (a).
   **Answer (owner, 2026-12-06):** (a): releases on the Moto; debug builds on the OnePlus and the emulator until v1.
5. Should this change's pull request amend PRD D-06 (public repository), §13 and §14 (`1.1.0` as the first full
   release; `0.x` pre-releases), and TRD §11.1 item 5 (size reported, not failed) and §11.2 (no Obtainium token; the
   versioned map name; the `release` Environment), with your approval of the wording? Recommended: yes, so the
   documents match what is built.
   **Answer (owner, 2026-12-06):** yes; the wording of each amendment is shown to the owner in the pull request for approval.

## Revisions

- **2026-12-07, AC-13 and AC-14 (owner, "Approve revision"):** TR-032 (change 009) removed the local emulator while
  this change was paused. AC-13 is checked by `LauncherIconScreenshotTest`'s images in dark and light (round mask,
  rounded-square mask, themed icon), approved by the owner, and seen on a phone at the first install; no launcher
  screenshot on an emulator. AC-14: the debug build still carries arm64-v8a and x86_64; its install is checked on the
  OnePlus, not on an emulator, until one exists again. CI's `release-build` still runs the start-up check on its own
  emulator.
