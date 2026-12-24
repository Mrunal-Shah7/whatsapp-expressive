# Spec: hardening before v1.1.0

**Status:** Draft
**Triage:** [TR-074](../../triage.md) · **Intent:** [intent.md](intent.md) · **Written:** 2026-12-24
**From:** [PRD §12](../../../PRD.md) NFR-1 to NFR-10, [§13](../../../PRD.md) M8, [§14](../../../PRD.md) acceptance
criteria 1 to 6; [TRD §13](../../../TRD.md) performance engineering, §10 Performance, §11 CI and release, §15 TR-4 and
TR-5, §7.2; [releasing.md](../../releasing.md); LW-002, LW-004, LW-005 · [build order](../../README.md#build-order) item 30
**Modules:** [10 Platform](../../system-review/10-platform.md), and every module whose measurement or check finds a
defect (01 to 09)
**EGM review:** not run

<!-- Status becomes: Accepted (owner, YYYY-MM-DD) | Superseded by change NNN.
     EGM review becomes the result line written by the egm-gate skill, or: skipped (role, YYYY-MM-DD): reason.
     It must be one of those two before the status is Accepted.
     Behaviour as a user or caller sees it. How to build it belongs in plan.md. -->

## Summary

ZapFast gets its first measured numbers and its first full release. A benchmark module measures cold start, scrolling
and opening a chat on the OnePlus, a Baseline Profile ships in the release build, memory, battery and notification
delay are measured by script, and CI fails any release build over 45 MB. After item 29, the owner uses a pre-release
on the Moto as their daily WhatsApp for seven days; when that soak passes and every blocker is closed, the session
prepares v1.1.0 and the owner approves and tags it.

The work comes in two parts (intent question 1). Part 1, after the UI overhaul, builds the measuring tools and the size
check. Part 2, after item 29, measures, fixes, runs the bug bash and the soak, and prepares the release.

## What will change

- **Benchmark module (`android/benchmark`):** today an empty shell. It gets Macrobenchmark tests for the journeys in
  TRD §13: cold start to the first drawn chat list, scrolling the chat list, opening a chat to its first bubbles,
  scrolling messages, and opening an image. Each prints its median (P50) and P90 and the share of janky frames. They
  run only on a phone by USB, through a script, never in CI (intent question 3).
- **Baseline Profile:** a generator in the same module walks the same journeys and writes
  `android/app/src/main/baseline-prof.txt`. The release build ships it with `profileinstaller`, so a fresh install
  starts with the hot paths already compiled. The file holds class and method names only (question 4).
- **Phone measuring script (`scripts/measure-phone.ps1`):** one script, like `phone-tests.ps1`, that takes the phone
  offline, installs a release-like build signed with the debug key so the archive stays (TR-064's way), runs the
  benchmarks, reads memory with `dumpsys meminfo` at idle in the background and while browsing, reads battery with
  `batterystats` over a timed idle, and writes one summary of numbers. It never clears app data and never uninstalls
  ZapFast.
- **Stress test for TR-4:** a test in the sample host builds 2,000 made-up chats and a 200-message page and times
  them crossing the bridge. Over 16 ms on the OnePlus means the bridge needs the redesign TR-4 names, which becomes
  its own change. Real chats are never used for it (intent question 2).
- **Size check:** CI's `release-build` job already reports the APK size. It now fails when the release arm64 APK is
  over 45,000,000 bytes (NFR-8), with the message "Release APK is <n> bytes, over the 45,000,000-byte limit (NFR-8)".
  The release workflow refuses an over-limit APK with the same words. The check starts failing only once part 1 has
  brought the APK under the limit (question 2).
- **Size work:** part 1 writes down what fills the APK (native library, Kotlin code, resources, fonts, each in bytes)
  in the build note, then shrinks it. The first thing tried is storing the Rust library compressed in the APK
  (question 1). Other steps the build note weighs: dropping unused font axes from Roboto Flex, checking that R8 and
  resource shrinking remove what they can, and Rust size settings. Any step that would remove a feature is the
  owner's choice.
- **Numbers written down:** each measuring run is logged in `docs/runs/` with the build, the phone, the date and the
  numbers against each NFR, and nothing from the chats. The NFR table in system review 10 shows the latest number
  beside each target.
- **Fault test for NFR-7:** a script sends test messages to the owner's own "You" chat and kills the app, reboots and
  cuts the network in the middle (question 3). Every message must arrive once, in order.
- **Bug bash:** every row of every module checklist (`docs/system-review/checklists/`) is run on the OnePlus, and one
  full pass on the Moto (PRD §14.1, question 6). Each defect gets a triage line.
- **Soak (part 2):** a pre-release `v0.8.<n>` from the real release pipeline goes on the Moto through Obtainium, and
  the owner uses it as their daily WhatsApp for seven days (intent question 6). Each day gets one entry in the soak
  log (question 7). A lost message, a disconnect the app can't recover from, or a P0 crash starts the seven days
  again; smaller bugs are logged and don't (intent question 7). NFR-4, NFR-5 and NFR-6 are read during the soak.
- **Core fork update:** once, before the soak, the core fork is rebased on upstream and its tests run; pushing the
  fork waits for the owner's go-ahead (intent question 8).
- **Release blockers list (`docs/release-checklist.md`):** a page listing every PRD §14 criterion with its evidence
  (a run log, a CI run, a checklist), every open triage line and open LW item with a proposal "block" or "later". The
  owner marks each one; LW-004 (release key) and LW-002 (protect `main`) always block (intent question 9).
- **Rollback written down (LW-005):** `docs/releasing.md` gets a section: a bad release is fixed by a newer version
  (`v1.1.1`), never by installing an older one, because Android refuses a downgrade without an uninstall, and an
  uninstall deletes the link and the archive (intent question 11).
- **OnePlus move, written down:** `docs/releasing.md` gets the steps to move the OnePlus from debug to the release
  build after v1.1.0: export the chats to keep with item 27's export, uninstall, install from Obtainium, link again
  (intent question 10).
- **Release prepared:** version `1.1.0` in the app's build file, release notes, the filled release checklist. The
  owner makes the key if not yet made, approves the run and pushes the `v1.1.0` tag (intent question 12).
- **PRD:** once NFR-1 and NFR-5 are measured, a `PRD: …` pull request removes "provisional" from them, for the owner
  to merge (intent question 4, PRD §17).

## What will not change

- **What the app does:** no screen, setting or behaviour changes because of this item, apart from fixes to defects
  that measuring or the bug bash finds, each its own triage line.
- **The targets:** NFR-1 to NFR-10 stay as the PRD has them. A missed target is fixed or brought to the owner; it is
  never relaxed by this change.
- **No telemetry:** every number comes from the phone by USB. Nothing is sent from the app.
- **CI on pull requests:** no benchmark runs in CI. Only the size check is added.
- **The OnePlus:** keeps the debug build and its archive until after v1.1.0.
- **Permissions and the archive:** untouched.

## Rules and edge cases

- **Build used for numbers:** release-like (minified, shrunk, Baseline Profile in, signed with the debug key so the
  archive stays), compiled with `CompilationMode.Partial` so the profile counts as it would on a fresh install. A
  debug build's numbers are never used against an NFR.
- **Phone state:** offline (the script turns off Wi-Fi and data), battery over 50%, not charging for battery runs,
  screen at the same brightness, three warm-up runs, then at least ten measured runs per journey. A run under other
  conditions is logged but not counted.
- **Which chat the benchmarks open:** the owner's own "You" chat for open-chat, scroll and image steps (question 4).
  If it has fewer than 200 messages, the script says so and the scroll result is marked short.
- **Nothing personal leaves the phone:** benchmark output, traces, the profile file and the run logs hold timings,
  sizes and code names only. Traces (`.perfetto-trace`) stay on the owner's computer and are never committed, since
  they can hold text from the screen.
- **Memory (NFR-4):** read 10 minutes after the app goes to the background (idle) and after five minutes of browsing
  chats; the PSS total of the app's process is counted.
- **Battery (NFR-5):** 24 hours of idle with the phone screen off on both phones, one run each, from `batterystats`
  (question 5). One run per phone counts; a result within 0.5% of the limit gets a second run.
- **Notification delay (NFR-6):** during the soak, the owner's test contact sends ten messages one day with the app
  in the background; the script compares each message's send time with the time Android posted its notification
  (`dumpsys notification`). The median goes in the soak log; no names or text are logged, and the contact stays out
  of the repository.
- **Size limit:** counted on the release arm64 APK after signing, in bytes, against 45,000,000 (NFR-8, as
  `scripts/release.mjs` already counts it). If a later change pushes it over, that change's CI fails, and the change
  must bring a size cut or an owner's choice.
- **Missed target:** the session tries what can be fixed and writes down what it tried. What still misses goes to
  the owner with the number, the cause found and the choices (intent question 4).
- **Soak day:** counts only if the app ran the whole day as the owner's only WhatsApp on that phone. A day the owner
  didn't use it, or the phone was off for more than two hours, doesn't count and doesn't restart the count.
- **Soak restart:** a lost or duplicated message, a disconnect that needed Relink or a reinstall, or a crash the
  owner rates P0, starts the seven days again from the next day with a new pre-release once fixed.
- **Crashes:** counted from Android's own crash records (`dumpsys dropbox` entries for ZapFast) by the script, since
  a release build can't be read with `run-as`. Only the count and the exception's class name are logged.
- **Log audit (PRD §14.6):** a release-build log of one day is scanned by a script for numbers, names and message
  text; the result logged is a count of matches, and the check passes at zero.
- **Release key:** the session never makes, reads or moves the key and never sets CI secrets.

## Alternatives considered

- **Benchmarks in CI on the emulator:** emulator timings don't match the phone and would fail at random. Device
  only (intent question 3).
- **Measuring with real chats on a test account:** no second account exists; the owner's archive, offline, is the
  real data, and the 2,000-chat test uses made-up data.
- **Raise the size limit to fit today's 45.2 MB:** the target is the owner's; shrinking comes first (intent
  question 5).
- **Soak on the OnePlus:** it runs debug and its archive would be lost moving to release (intent question 6).
- **Native library kept uncompressed (today):** faster install and a slightly faster first load, but it is the
  largest part of the APK as stored. Compressed, Android unpacks it once at install; the cold start is measured
  before and after, so the choice rests on numbers (question 1).

## Risks and limits

- **Shrinking breaks something:** R8 or resource changes can remove code that is used by reflection (UniFFI's JNA).
  The release-startup check (`scripts/release-startup-check.sh`) and the bug bash run after every size step.
- **Benchmarks harm the archive:** the script refuses to run if it would uninstall or clear data, and installs over
  the existing app with the same signature.
- **Soak finds a P0 late:** the seven days restart; v1.1.0 waits. This is the point of the soak.
- **Battery runs take a day each:** part 2's timeline is at least nine days; the owner chooses when they run.
- **Numbers vary between runs:** ten runs and P50/P90 limit it; a result within 5% of a target is run again.
- **The phone's own updates change results:** each run log records the Android build.

## Acceptance criteria

| ID | When | Then | Checked by |
|---|---|---|---|
| AC-1 | Part 1 runs `scripts/measure-phone.ps1` on the OnePlus | It prints P50 and P90 cold start, janky-frame share for both scrolls, open-chat time, PSS idle and browsing, and logs a run in `docs/runs/` with no chat names or text | run log; review of the log |
| AC-2 | The release APK is built | It contains `baseline-prof.txt` compiled in, and `profileinstaller` is in the app | CI release-build job; APK listing in the build note |
| AC-3 | The release APK is over 45,000,000 bytes on a pull request (after part 1) | CI's release-build job fails with the NFR-8 message | CI run on a test branch that pads the APK |
| AC-4 | Part 1 ends | The release APK is at or under 45,000,000 bytes, and the build note lists what fills it before and after | CI size line; build note |
| AC-5 | The 2,000-chat and 200-message stress test runs on the OnePlus | Its time crossing the bridge is printed; over 16 ms opens a triage line for the TR-4 redesign | test output in a run log |
| AC-6 | Part 2 measures on the OnePlus | NFR-1, NFR-2, NFR-3, NFR-4, NFR-8 each have a number against the target; a miss has a triage line or the owner's choice | run log; system review 10 NFR table |
| AC-7 | The battery runs end | NFR-5 has a number on each phone | run logs |
| AC-8 | The NFR-7 fault script runs (kill, reboot, network loss) in the "You" chat | Every test message arrives exactly once and in order | run log |
| AC-9 | The bug bash ends | Every checklist row has a result on the OnePlus, one full pass on the Moto is logged, and every P0 and P1 defect is fixed or marked by the owner | checklists; triage |
| AC-10 | The soak runs | Seven counted days in a row with one log entry each, no restart event on the last seven; NFR-4, NFR-5, NFR-6 read during it | soak log in `docs/runs/` |
| AC-11 | The log audit runs on a day of release-build logs | Zero matches for numbers, names and message text | run log |
| AC-12 | The release is prepared | `docs/release-checklist.md` shows every §14 criterion with evidence and every open item marked by the owner; LW-004 and LW-002 closed | the page; LW list |
| AC-13 | A reader opens `docs/releasing.md` | It has the rollback section (fix forward, never downgrade) and the OnePlus move steps | review |
| AC-14 | Any part of this change | Nothing from real chats is committed, no app data is cleared, ZapFast is never uninstalled, no tag is pushed and no key or secret is touched by the session | review of the pull requests |

## Concerns

- Removing "provisional" from NFR-1 and NFR-5 changes the PRD, which only the owner's `PRD: …` pull request may do
  (PRD §17). The spec prepares it; the owner merges it.
- Pushing the core fork, making the key, setting secrets, protecting `main` and pushing the tag are the owner's steps
  (CLAUDE.md, Safety).

## Questions for the owner

1. Should the Rust library be stored compressed in the APK, if the build note shows it brings the APK under 45 MB and
   cold start stays within NFR-1? Recommendation: yes, decided by the before-and-after numbers.
   **Answer (owner, 2026-12-24):** yes.
2. Should the size check fail builds from the end of part 1 (once under 45 MB), with the release workflow refusing an
   over-limit APK too? Recommendation: yes, so later items can't grow it back.
   **Answer (owner, 2026-12-24):** yes.
3. Should the NFR-7 fault test send its test messages only to your own "You" chat? Recommendation: yes, so nobody
   else gets them.
   **Answer (owner, 2026-12-24):** yes.
4. Should the benchmarks and the Baseline Profile generator open your "You" chat for the open-chat, scroll and image
   steps, with the profile file holding code names only? Recommendation: yes.
   **Answer (owner, 2026-12-24):** yes.
5. Should NFR-5 battery be measured with a 24-hour idle on both phones, one run each? Recommendation: yes; the Moto's
   run can happen during the soak.
   **Answer (owner, 2026-12-24):** yes.
6. Should the bug bash be every checklist row on the OnePlus plus one full pass on the Moto, with P0 and P1 defects
   fixed before the soak starts? Recommendation: yes.
   **Answer (owner, 2026-12-24):** yes.
7. Should each soak day's entry be your three answers (any message missing or late, any crash, any stuck
   disconnect) plus the script's numbers (battery, memory, crash count, connection state), with no names or text?
   Recommendation: yes; it takes about a minute a day.
   **Answer (owner, 2026-12-24):** yes.
8. Should I run the EGM review on this spec before you accept it? Recommendation: yes, as for the other specs.
   **Answer (owner, 2026-12-24):** yes.

## Revisions

- 2026-12-24: the owner's answers recorded (yes to all eight).
