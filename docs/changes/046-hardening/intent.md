# Intent: hardening and the v1.1.0 release

**Status:** Accepted (owner, 2026-12-24)
**Triage:** [TR-074](../../triage.md) · **Raised by:** Owner · **Written:** 2026-12-24 by Claude, with the owner
**From:** [PRD §12](../../../PRD.md#12-non-functional-requirements) NFR-1 to NFR-10 (NFR-11 for 1:1 calls);
[PRD §13](../../../PRD.md#13-milestones-and-release-plan) M8; [PRD §14](../../../PRD.md#14-v1-110-acceptance-criteria);
[TRD §13](../../../TRD.md#13-performance-engineering) (Baseline Profile, startup path, memory, battery);
TRD §10 (performance tests on a physical device before releases); TRD §15 TR-4 and TR-5; TRD §7.2 (the 24 h soak
and the alarm nudge); [docs/releasing.md](../../releasing.md); later work LW-002, LW-004, LW-005
**Build order:** 30

<!-- Status becomes: Accepted (owner, YYYY-MM-DD) | Rejected (owner, date): reason | Superseded by change NNN.
     Why and for whom. No solution design, no file names. -->

## Problem

When the last feature item merges, nothing yet shows that ZapFast is fast, small and steady enough to be the
owner's daily WhatsApp on the second phone, or that it is ready to be called v1.1.0. The PRD sets the bar (§12,
§14) and the M8 milestone names the work (benchmarks and a Baseline Profile, a 7-day soak, a bug bash, the release),
but none of it exists:

- **No measurements.** NFR-1 (cold start ≤ 1.0 s P50), NFR-2 (≤ 1% janky frames at 120 Hz) and NFR-3 (tap to first
  bubbles ≤ 250 ms) are to be measured with Macrobenchmark; the `benchmark` module is an empty shell ("Empty until
  build-order item 30") and the app ships no Baseline Profile, so every cold start compiles from scratch. The
  scrolling runs so far (changes 023 to 026) used `gfxinfo` on debug builds, which says little about the release
  app. NFR-1 and NFR-5 are still marked provisional in the PRD.
- **No memory or battery numbers.** NFR-4 (≤ 150 MB idle, ≤ 350 MB browsing) and NFR-5 (≤ 3% per 24 h idle on top
  of the baseline) have never been measured; TRD TR-5's 24 h Doze soak and the alarm nudge it may call for (TRD
  §7.2) are still open.
- **The APK is already at the limit.** Item 8 measured the release APK at 45.2 MB against NFR-8's 45 MB, and the
  owner made the CI size line report only (2026-12-06), with "item 30 owns the size". Items 11 to 29 add code,
  screens and assets (stickers, calls, video), so it will grow.
- **No soak.** PRD §14.3 asks for 7 days of daily use with no lost messages, no unrecoverable disconnect and no
  crash in a P0 flow. Nothing says which build, which phone, how it is logged or what restarts the count.
- **No release yet.** No version has been published (the releases page is empty); the release key and secrets
  (LW-004) are the owner's steps in `docs/releasing.md`; `main` is not protected (LW-002); there is no rollback story
  (LW-005). The OnePlus runs debug builds "until v1" (spec 008, question 4), and a debug build cannot be replaced by a
  release without an uninstall, which deletes the link and the archive (PRD R-10).
- **No one place checks §14.** The v1.1.0 criteria (every P0 and P1 requirement verified on the OnePlus with a full
  pass on the Moto, NFR-1 to NFR-10, the soak, design review in light, dark, AMOLED and 2.0× font, CI green, the log
  audit) are spread over every item's build notes.

## Proposed outcome

- **Measured, on the phone.** A repeatable way to measure cold start, chat-list and conversation scrolling, opening a
  chat, memory and idle battery on the OnePlus, with each number written down against its NFR, and the same pass
  once on the Moto before the release.
- **A Baseline Profile in the release app** covering start-up, scrolling the chat list, opening a chat, scrolling
  messages and opening media (TRD §13), kept up to date before each release.
- **Within the size limit, and kept there.** What makes up the APK is known, the release APK is at or under 45 MB,
  and CI keeps it there.
- **A 7-day soak** on an agreed build and phone, logged day by day, with the rules for what ends or restarts it.
- **A bug bash** that leaves no open P0 or P1 defect, and a decision on every open triage line and later-work row:
  fixed, or agreed by the owner not to block v1.1.0.
- **v1.1.0 prepared**: the §14 checklist filled in with evidence, release notes, the version, and the steps for the
  owner, who approves and tags it. Obtainium installs and updates it on the phones.

The owner would notice it as a faster first open, smoother lists, a smaller update download, and a tagged v1.1.0
they trust as their daily WhatsApp.

## Affected users and systems

- **Users:** the owner, on the OnePlus Nord CE 4 (acceptance) and the Moto Edge 40 Neo (the full pass), as a daily
  driver.
- **Modules:** [10 Platform](../../system-review/10-platform.md) (the `benchmark` module, the Baseline Profile, the
  size check, CI, the release), and whatever the measurements and the bug bash find in modules 01 to 09.
- **Outside systems:** WhatsApp's servers and the owner's primary phone (during the soak the app is used for real);
  GitHub (Actions, the release, the `release` Environment); Obtainium on the phones.

## Constraints

- **Documents now, build later** (owner, 2026-12-22): only the intent, spec and plan are written in this
  environment. Building waits until the UI overhaul (step 3c, TR-054, change 027) is done and happens in the owner's
  own Claude Code session. The measurements that count are taken after the last feature item merges (the build
  order says item 30 needs all the others).
- **One heavy job at a time** (CLAUDE.md, TR-032): benchmark and profile runs are Gradle builds plus a device run;
  they never overlap another session's build.
- **The phone and the real account.** Device runs go through a script, by USB cable, on the OnePlus only, as
  `phone-tests.ps1` and `scroll-phone.ps1` do (no local emulator, owner, 2026-12-07). The soak is the owner's own
  normal use of their real account; nothing from real chats (names, numbers, text, screenshots, traces) goes into
  the repository, logs or commits (CLAUDE.md "Safety", PRD F-SEC-8).
- **Releases and the key are the owner's.** Tagging (`v*` starts a release), the release key, the CI secrets and the
  `release` Environment approval are never done by a session without the owner's word each time (CLAUDE.md
  "Safety"). Item 30 prepares v1.1.0 and stops.
- **Real numbers, not relaxed ones.** A missed target is reported as missed; an NFR changes only by the owner's
  word in a `PRD: …` pull request (PRD §17).
- **What must not change:** what the app does for the owner. Hardening changes how fast and how small, not
  behaviour; anything that would change behaviour becomes its own triage line.
- **Work it meets** (checked 2026-12-24 on `main` and the open pull requests): item 8 built the release pipeline and
  the size line; item 29 does the accessibility audit and motion polish (NFR-10 and §14.4 reuse its results); items
  25 and 26 own NFR-11's call checks; item 31 (P2) is after this item in the build order.

## Open questions

For the owner, in one message. Each has a recommendation.

1. **When the tooling is built.** Build the measuring tools (the benchmark set, the Baseline Profile generator, the
   phone script and the size check) first, right after the overhaul, so items 11 to 29 can see their effect as they
   go; and take the measurements that count, the soak and the release after item 29? Or build all of item 30 at the
   end? Recommendation: the tools early, as plan part 1; the measuring, fixes and release as part 2, after item 29.
   **Answer (owner, 2026-12-24):** yes.

2. **What data the benchmarks run on.** Run them on the real app with the phone offline, reading the owner's real
   archive (realistic sizes, nothing sent, nothing from it kept but the numbers), as `scroll-phone.ps1` does; and
   TRD TR-4's stress case (a 2,000-chat list, a 200-message page) on made-up data in the sample host? Recommendation:
   yes, both.
   **Answer (owner, 2026-12-24):** yes.

3. **Where they run.** The OnePlus by USB through a script that takes the phone offline and puts the network back,
   on a release-like build; one full pass on the Moto before v1.1.0; no performance measuring in CI (an emulator's
   numbers mean nothing for 120 Hz)? Recommendation: yes.
   **Answer (owner, 2026-12-24):** yes.

4. **When a target is missed.** Item 30 fixes what it can (the Baseline Profile, the startup path, Compose and FFI
   costs from TRD §13). Whatever is still missed comes back to you as a choice before v1.1.0: more work, or a changed
   NFR in a `PRD: …` pull request. Recommendation: yes, and NFR-1 and NFR-5 lose "provisional" once measured.
   **Answer (owner, 2026-12-24):** yes.

5. **APK size.** Find what fills the APK (the core's native library, Roboto Flex at 1.8 MB, Compose, the libraries
   later items add), shrink what can be shrunk without changing behaviour, then make the CI size line fail a pull
   request whose release APK passes 45 MB. If 45 MB cannot be reached without dropping a feature, you choose.
   Recommendation: yes; the spec weighs storing the native library compressed (a smaller download, a little more
   to unpack on install) against today's uncompressed one.
   **Answer (owner, 2026-12-24):** yes.

6. **Which build and phone for the soak.** Today releases go on the Moto and debug builds stay on the OnePlus. Run
   the 7-day soak on the Moto with a pre-release from the real pipeline (`v0.8.x`, PRD §13), used as your daily
   WhatsApp, while the OnePlus keeps the debug build for fixes? Recommendation: yes; it tests the signed APK,
   Obtainium updates and the release build's own settings, without an uninstall on the OnePlus.
   **Answer (owner, 2026-12-24):** yes.

7. **What ends or restarts the soak.** A lost message, a disconnect that does not recover by itself, or a crash in
   a P0 flow is fixed, and the 7 days start again from the fixed build. Smaller bugs are logged and fixed, and do not
   restart it. Each day gets a short entry in a run log: crashes, reconnects, battery, memory, anything odd.
   Recommendation: yes; NFR-4, NFR-5 and NFR-6 are measured during the soak.
   **Answer (owner, 2026-12-24):** yes.

8. **The core before the soak.** Rebase the core fork on upstream once before the soak starts, so v1.1.0 carries a
   current WhatsApp protocol (PRD R-2, NFR-12); the push to the fork stays your go-ahead (CLAUDE.md "Safety").
   Recommendation: yes, and the soak runs on that core.
   **Answer (owner, 2026-12-24):** yes.

9. **What blocks v1.1.0.** Every open triage line (today TR-022, TR-026, TR-029, TR-040 and whatever items 11 to 29
   leave) and later-work row (LW-002, LW-004, LW-005) is listed with a proposal, and you mark each as "blocks
   v1.1.0" or "later". Recommendation: yes, with LW-004 (the release key) and LW-002 (protecting `main`) blocking,
   and P2 work (item 31) not blocking.
   **Answer (owner, 2026-12-24):** yes.

10. **The OnePlus after v1.1.0.** The OnePlus moves from the debug build to the release, which means one uninstall,
    relinking and the history sync again (PRD R-10). Do it once, after v1.1.0 is published, with an export of any
    chat worth keeping first (item 27)? Or keep the OnePlus on debug builds? Recommendation: move it once, after the
    release, so both phones update through Obtainium.
    **Answer (owner, 2026-12-24):** yes.

11. **A way back (LW-005).** Android blocks installing an older version over a newer one. For v1.1.0, write the
    rollback story down rather than build one: a bad release is fixed by a newer version (for example `v1.1.1`), never
    by a downgrade, and the notes say so. Recommendation: yes.
    **Answer (owner, 2026-12-24):** yes.

12. **Who does what at the release.** The session prepares everything: the version, the notes, the §14 checklist
    with its evidence and the Baseline Profile; you make the key if not done, approve the run and push the `v1.1.0`
    tag. Recommendation: yes; nothing is tagged without your word that day.
    **Answer (owner, 2026-12-24):** yes.

## Revisions

- 2026-12-24: the owner's answers recorded under each question (yes to every recommendation; "proceed with
  your recommended options for all of them").
- 2026-12-24: accepted by the owner.
