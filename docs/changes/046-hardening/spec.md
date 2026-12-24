# Spec: hardening before v1.1.0

**Status:** Accepted (owner, 2026-12-24)
**EGM review:** spec 2026-12-24: 2 blocker, 19 major, 7 nit; 22 fixed, 0 contested, 5 escalated, 1 declined
**Triage:** [TR-074](../../triage.md) · **Intent:** [intent.md](intent.md) · **Written:** 2026-12-24
**From:** [PRD §12](../../../PRD.md) NFR-1 to NFR-11, [§13](../../../PRD.md) M8, [§14](../../../PRD.md) acceptance
criteria 1 to 6, §5 principle 6, §4.3, D-07; [TRD §13](../../../TRD.md) performance engineering, §10 Performance, §11
CI and release, §15 TRD TR-4 and TRD TR-5, §7.2; [releasing.md](../../releasing.md); LW-002, LW-004, LW-005 ·
[build order](../../README.md#build-order) item 30
**Modules:** [10 Platform](../../system-review/10-platform.md) (benchmark module, scripts, CI, release),
[08 Notifications and system](../../system-review/08-notifications-and-system.md) (crash handler, connection service),
[02 Chat list and organization](../../system-review/02-chat-list-and-organization.md) and
[03 Conversation and messaging](../../system-review/03-conversation-and-messaging.md) (the measuring marks), and every
module whose measurement or check finds a defect (01 to 09)

<!-- Status becomes: Accepted (owner, YYYY-MM-DD) | Superseded by change NNN.
     EGM review becomes the result line written by the egm-gate skill, or: skipped (role, YYYY-MM-DD): reason.
     It must be one of those two before the status is Accepted.
     Behaviour as a user or caller sees it. How to build it belongs in plan.md. -->

## Summary

ZapFast gets its first measured numbers and its first full release. A benchmark module measures cold start, scrolling
and opening a chat on the OnePlus, a Baseline Profile ships in the release build, memory, battery and notification
delay are measured by script, and CI fails any release build over 45 MB. After item 29, the owner uses a pre-release
on the Moto as their daily WhatsApp for seven days; when that soak passes and every blocker is closed, the session
prepares v1.1.0 on the soaked commit and the owner approves and tags it.

The work comes in two parts (intent Q1). **Part 1**, after the UI overhaul, builds the measuring tools and the size
check and brings the APK under 45 MB. **Part 2**, after item 29, measures, fixes, runs the bug bash and the soak, and
prepares the release. Every bullet below names its part.

**Words used here.** The *link* is ZapFast's companion-device connection to the owner's WhatsApp account; *Relink*
makes a new one. The *archive* is ZapFast's local encrypted message store on the phone. An uninstall, or an install
with another signing key, deletes both. A *release-like build* is the release build (minified, shrunk, Baseline
Profile in) signed with the debug key so it installs over the OnePlus's debug app without losing the archive (TR-064).
"Spec Q" means a question in this spec; "intent Q" one in the intent.

## What will change

- **Benchmark module, part 1 (`android/benchmark`):** today an empty shell. It gets Macrobenchmark tests for the
  journeys that have a target: cold start (NFR-1), chat-list scroll and message scroll (NFR-2), and open chat to first
  bubbles (NFR-3). They run only on a phone by USB, through the measuring script, never in CI (intent Q3).
- **Baseline Profile, part 1:** generated with the `androidx.baselineprofile` Gradle plugin's own non-minified build
  variants, walking startup, chat-list scroll, open chat, message scroll and opening an image (TRD §13). The release
  build ships it with `profileinstaller`, which has Android compile those paths soon after install instead of waiting
  for days of use. The file holds class and method names only (spec Q4). It is generated again on the release
  candidate commit in part 2.
- **Measuring marks in the app, part 1:** small changes nobody sees (spec Q12): the app reports "fully drawn" once
  the chat list's first page is on screen; a trace section marks a chat's first bubbles drawn; the release manifest is
  `profileable` by the shell so a benchmark can read it; a debug-only entry point in the bridge for the stress test.
  No screen, setting or permission changes.
- **Measuring script, part 1 (`scripts/measure-phone.ps1`):** one script beside `phone-tests.ps1`. It installs only
  with `adb install -r` over the existing app, and runs the benchmark APK with `am instrument`, so Gradle's
  connected install and uninstall tasks never touch a phone. Before and after each run it reads ZapFast's
  `firstInstallTime` and stops with "ZapFast was reinstalled: stop and check the archive" if it changed. It never
  clears app data and never uninstalls ZapFast. It writes one summary of numbers per run. `phone-tests.ps1` keeps the
  instrumented tests; `scroll-phone.ps1` stays for quick checks; `measure-phone.ps1` is the one whose numbers count.
- **Bridge stress test (TRD TR-4), parts 1 and 2:** a `core:bridge` instrumented test, run by `phone-tests.ps1`,
  builds a made-up 2,000-chat list and a 200-message page through the debug-only entry point and times each from the
  Kotlin call to decoded Kotlin objects: the median of 20 runs. Over 16 ms on the OnePlus means the bridge needs the
  TRD TR-4 redesign, which becomes its own change. Part 1 runs it as an early warning; part 2's number counts, since
  items 11 to 29 grow the payloads. Real chats are never used (intent Q2).
- **Size work, part 1:** the build note lists what fills the APK (each native library, Kotlin code, resources, fonts,
  in bytes) before and after. First the NDK's `libc++_shared.so` (9.5 MB in spec 008) is stripped or linked
  statically, which costs nothing at run time; the Rust library is stored compressed only if the APK is still over
  45 MB, with cold start measured before and after (spec Q1, spec Q11). Unused Roboto Flex axes and R8 and resource
  shrinking are checked next. A step that would remove a feature is the owner's choice.
- **Size check, part 1:** CI's `release-build` job reuses `scripts/release.mjs`'s size line and fails when the
  release arm64 APK is over 45,000,000 bytes (NFR-8): "Release APK is <n> bytes, over the 45,000,000-byte limit
  (NFR-8)". The release workflow refuses an over-limit APK with the same words. Both start failing once part 1 has
  brought the APK under the limit (spec Q2).
- **NFR table, part 1:** system review 10 gets one table for NFR-1 to NFR-11: target, conditions, tool, statistic,
  runs, part and evidence (see Rules). Each row's latest number points to its run log.
- **Run logs, parts 1 and 2:** each measuring run is logged in `docs/runs/` with the commit, the build, the phone, its
  Android build, the date and the numbers against each NFR, and nothing from the chats.
- **Fault test for NFR-7, part 2:** the owner types ten short numbered test messages ("t1" to "t10") in their own
  "You" chat (spec Q3, spec Q10). Between them the script kills the app, reboots the phone and cuts the network. The
  owner checks on their main phone that each arrived once and in order. Nothing is sent by a script: PRD principle 6
  is "No automation, ever".
- **Bug bash, part 2:** first a coverage check maps every P0 and P1 requirement in PRD §9 to a row in a module
  checklist (`docs/system-review/checklists/`); a requirement with no row gets one. Then every row is run on the
  OnePlus, and one full pass on the Moto (PRD §14.1, spec Q6). Each defect gets a triage line.
- **Soak, part 2:** a pre-release `v0.8.<n>` from the real release pipeline goes on the Moto through Obtainium, and
  the owner uses it as their daily WhatsApp for seven counted days (intent Q6, spec Q13). Each day gets one entry in
  the soak log (spec Q7). NFR-6 is read during it.
- **Core fork update, part 2:** once, before measuring, the core fork is rebased on upstream and its tests run;
  pushing the fork waits for the owner's go-ahead (intent Q8).
- **Release checklist, part 2 (`docs/release-checklist.md`):** every PRD §14 criterion with its evidence, all from
  the soaked commit (a run log, a CI run, a checklist), and every open triage line and open LW item with a proposal
  "block" or "later". The owner marks each one; LW-004 (release key) and LW-002 (protect `main`) always block (intent
  Q9).
- **`docs/releasing.md`, part 2:** section 7 "A wrong release" already says to fix forward; it gets the reason in full
  (intent Q11, LW-005) and a new section on moving the OnePlus from debug to release after item 31: export the chats to
  keep with item 27's export, uninstall, install from Obtainium, link again (spec Q9).
- **Release prepared, part 2:** release notes and the filled checklist for the soaked commit. The version comes from
  the `v1.1.0` tag, as change 008 set (versionName 1.1.0, versionCode 10100). The owner approves the run and pushes
  the tag (intent Q12).
- **PRD, part 2:** once NFR-1 and NFR-5 are measured, a `PRD: …` pull request removes "provisional" from them, for the
  owner to merge (intent Q4, PRD §17).

## What will not change

- **What the app does:** no screen, setting, permission or behaviour a user sees changes because of this item. The
  measuring marks are invisible. Fixes to defects the measuring or the bug bash finds are each their own triage line.
- **The targets:** NFR-1 to NFR-11 stay as the PRD has them. A missed target is fixed or brought to the owner; it is
  never relaxed by this change.
- **No telemetry:** every number comes from the phone by USB. Nothing is sent from the app.
- **CI on pull requests:** no benchmark runs in CI, and no profile is generated there. Only the size check is added.
- **The OnePlus:** keeps the debug build and its archive until item 31 is done (spec Q9).
- **Permissions and the archive:** untouched.

## Rules and edge cases

- **Two sets of phone conditions.**
  - *Bench runs* (NFR-1, NFR-2, NFR-3, NFR-4 browsing, the stress test): on USB, Wi-Fi and data off, battery over
    50%, the same brightness, the display fixed at 120 Hz, three warm-up runs and then at least ten measured runs.
  - *Connected runs* (NFR-4 idle, NFR-5, NFR-6): Wi-Fi on, cable unplugged, screen off; the script resets the
    battery stats when it starts and reads them when the phone is plugged back in.
  - A run under other conditions is logged but not counted. No ROM or system update during a measuring series; each
    run log records the Android build.
- **Build used for numbers:** a release-like build of the commit named in the log, with `CompilationMode.Partial` so
  the profile counts as it would after install. A debug build's numbers are never used against an NFR.
- **Which chat the benchmarks open:** the owner's own "You" chat (spec Q4). If it has fewer than 200 messages the
  script says so and the scroll result is marked short. App lock, if on, is turned off for bench runs by the owner and
  on again after.
- **NFR table rows (statistic and evidence):**

  | NFR | Target (PRD §12) | Conditions | Tool and statistic | Part | Evidence |
  |---|---|---|---|---|---|
  | NFR-1 | Cold start ≤ 1.0 s P50, ≤ 1.5 s P90, to "fully drawn" | bench | Macrobenchmark startup, 10 runs | 2 | run log |
  | NFR-2 | ≤ 1% janky frames at 120 Hz, both scrolls | bench | Macrobenchmark frame timing (frames over their deadline), 10 runs | 2 | run log |
  | NFR-3 | Tap to first bubbles ≤ 250 ms, cached chat | bench | trace section, median of 10 | 2 | run log |
  | NFR-4 | ≤ 150 MB PSS idle; ≤ 350 MB browsing | idle: connected, 10 min after backgrounding; browsing: bench, after 5 min | `dumpsys meminfo` total PSS | 2 | run log |
  | NFR-5 | ≤ 3% per 24 h on top of baseline | connected, 24 h, each phone | `batterystats`: ZapFast's own share over 24 h, beside a 24 h baseline with ZapFast force-stopped | 2 | run logs |
  | NFR-6 | ≤ 2 s median | connected, during the soak | server time the app shows vs the notification's post time, same phone, automatic time; ten messages from the owner's test contact | 2 | soak log |
  | NFR-7 | zero lost sends | kill, reboot, network loss | the owner's ten numbered messages | 2 | run log |
  | NFR-8 | ≤ 45,000,000 bytes | CI | `release.mjs` size line | 1 | CI run |
  | NFR-9 | security | — | review 09's rules and its checklist rows, the log audit | 2 | checklist, run log |
  | NFR-10 | accessibility | — | the TalkBack and 2.0× font rows of every checklist | 2 | checklists |
  | NFR-11 | 1:1 calls | — | item 25's call rows | 2 | checklist |

- **Re-runs:** one rule for every number: a result within 5% of its target (5% of the target's value) is run again,
  and the second result counts.
- **TRD TR-5:** each connected 24 h run logs the minutes the link was down. More than 10 minutes in the 24 h opens a
  triage line for the alarm nudge (TRD §7.2).
- **NFR-6 time:** both times come from the same phone with automatic time on, so the two clocks are not compared. The
  test contact's name stays out of the repository.
- **Nothing personal goes into the repository:** benchmark output, the profile file and the run logs hold timings,
  sizes and code names only. Traces (`.perfetto-trace`) and raw logs stay on the owner's computer and are never
  committed, since they can hold text from the screen.
- **Size limit:** counted on the release arm64 APK after signing, in bytes, against 45,000,000. If a later change
  pushes it over, that change's CI fails, and the change must bring a size cut or an owner's choice.
- **Missed target:** the session tries what can be fixed and writes down what it tried. What still misses goes to the
  owner with the number, the cause found and the choices (intent Q4).
- **Part 2 order:** the owner makes the release key and protects `main` (LW-004, LW-002); the core fork is rebased;
  measuring; coverage check and bug bash, with P0 and P1 defects fixed; the Moto's 24 h battery run; the owner checks
  WhatsApp has a free linked-device slot (four at most, PRD §4.3); the soak; the release. The first `v0.8.<n>` needs
  the key, so the key comes first.
- **Soak day:** counts if ZapFast ran all day and is the app the owner read and answered chats in that day; the
  official companion app may stay linked beside it (PRD D-07). A day that doesn't count (not used, or the phone off for
  more than two hours) is skipped: it neither counts nor restarts.
- **Soak restart:** only a restart event starts the seven days again: a lost or duplicated message, a disconnect that
  needed Relink or a reinstall, or a crash in a P0 feature (a PRD §9 requirement marked P0). After the fix, a new
  pre-release, and the count starts on the next day. Smaller defects are logged and go into v1.1.1, unless the owner
  chooses to fix one now and restart (spec Q13).
- **Release commit:** v1.1.0 is tagged on the exact commit the last seven counted days ran.
- **Crashes:** the script reads Android's own records (`dumpsys dropbox`, crash and ANR entries for ZapFast) every
  day of the soak, since a release build can't be read with `run-as` and the records are kept only a few days. Only
  the count and the exception's class name are logged. Item 29's crash handler passes every crash on to Android's.
- **Log audit (PRD §14.6):** through one soak day the script saves the release build's log to the owner's computer.
  The owner types a few marker words in the "You" chat that day. A script searches the saved log for those markers and
  for the shapes of phone numbers, WhatsApp IDs, keys and pairing payloads. The result logged is a count of matches;
  the check passes at zero. No list of real names or texts is needed.
- **Release key:** the session never makes, reads or moves the key and never sets CI secrets.

## Alternatives considered

- **Benchmarks or profile generation in CI on the emulator:** emulator timings don't match the phone and would fail
  at random. Device only (intent Q3).
- **Measuring with real chats on a test account:** no second account exists; the owner's archive, offline, is the real
  data, and the stress test uses made-up data.
- **Raise the size limit to fit today's 45.2 MB:** the target is the owner's; shrinking comes first (intent Q5).
- **Per-item size budgets with a warning line:** more rules than one hard limit needs; each change that grows the APK
  already fails CI.
- **Soak on the OnePlus:** it runs debug and its archive would be lost moving to release (intent Q6).
- **Compress the native library first:** it costs a slightly slower first load; stripping `libc++_shared.so` costs
  nothing, so it goes first (spec Q11).
- **A script sends the NFR-7 test messages:** breaks "No automation, ever"; the owner types them (spec Q10).
- **Move the OnePlus right after v1.1.0:** no phone would then take debug-signed builds for item 31 (spec Q9).

## Risks and limits

- **Shrinking breaks something:** R8 or resource changes can remove code used by reflection (UniFFI's JNA). The
  release-startup check (`scripts/release-startup-check.sh`) and the bug bash run after every size step.
- **Tools harm the archive:** only `measure-phone.ps1` installs ZapFast, over the existing app; the install-time check
  stops the run if anything reinstalled it.
- **Soak finds a P0 late:** the seven days restart; v1.1.0 waits. This is the point of the soak.
- **Battery runs take a day each:** part 2 lasts at least ten days; the owner chooses when they run.
- **Numbers vary between runs:** ten runs, P50 and P90, and the re-run rule limit it.
- **The phone's own updates change results:** each run log records the Android build.
- **Linked-device slots:** WhatsApp allows four; the Moto link needs one free, checked before the soak.

## Acceptance criteria

| ID | When | Then | Checked by |
|---|---|---|---|
| AC-1 | Part 1 runs `scripts/measure-phone.ps1` on the OnePlus | It prints P50 and P90 cold start, janky-frame share for both scrolls, open-chat time and PSS browsing, and logs a run in `docs/runs/` with no chat names or text | run log; review of the log |
| AC-2 | `measure-phone.ps1` runs | ZapFast's `firstInstallTime` is the same before and after; a forced reinstall on a throwaway emulator install makes the script stop with its message | run log; part 1 test on the emulator |
| AC-3 | The release APK is built | It contains a Baseline Profile generated from the same commit, and `profileinstaller` is in the app | CI release-build job; build note |
| AC-4 | The release APK is over 45,000,000 bytes on a pull request, after part 1 | CI's release-build job fails with the NFR-8 message, and the release workflow refuses the same APK | CI run on a test branch that pads the APK |
| AC-5 | Part 1 ends | The release APK is at or under 45,000,000 bytes, and the build note lists what fills it before and after | CI size line; build note |
| AC-6 | The bridge stress test runs on the OnePlus | It prints the median of 20 runs for 2,000 chats and for 200 messages; over 16 ms opens a triage line for TRD TR-4 | test output in a run log |
| AC-7 | Part 2 measures | NFR-1 to NFR-5 and NFR-8 each have a number against the target under the table's conditions; a miss has a triage line or the owner's choice | run logs; review 10 NFR table |
| AC-8 | A connected 24 h run ends | NFR-5 has a number on that phone beside a baseline run, and the link-down minutes are logged | run logs |
| AC-9 | The NFR-7 fault test runs | Each of the owner's ten numbered messages arrived exactly once and in order | run log |
| AC-10 | The bug bash ends | Every P0 and P1 requirement maps to a checklist row; every row has a result on the OnePlus; one full pass on the Moto is logged; every P0 and P1 defect is fixed or marked by the owner | checklists; triage |
| AC-11 | The soak ends | Seven counted days in a row, each with a log entry and its crash count, and no restart event among them; NFR-6's median is logged | soak log in `docs/runs/` |
| AC-12 | The log audit runs on a soak day's saved log | Zero matches | run log |
| AC-13 | The core fork is rebased | Its tests pass, and the push waited for the owner's go-ahead | the fork's CI; the pull request |
| AC-14 | The release is prepared | `docs/release-checklist.md` shows every §14 criterion with evidence from the soaked commit and every open item marked by the owner; LW-004 and LW-002 closed; the release notes name that commit | the page; LW list |
| AC-15 | NFR-1 and NFR-5 have numbers | A `PRD: …` pull request removing "provisional" is open for the owner | the pull request |
| AC-16 | A reader opens `docs/releasing.md` | Section 7 gives the reason for fix-forward, and a section gives the OnePlus move steps | review |
| AC-17 | Any part of this change | Nothing from real chats is committed, no app data is cleared, ZapFast is never uninstalled by a tool, no tag is pushed and no key or secret is touched by the session | review of the pull requests |

## Concerns

- Removing "provisional" from NFR-1 and NFR-5 changes the PRD, which only the owner's `PRD: …` pull request may do
  (PRD §17). The spec prepares it; the owner merges it.
- Pushing the core fork, making the key, setting secrets, protecting `main` and pushing the tag are the owner's steps
  (CLAUDE.md, Safety).
- Moving the OnePlus after item 31 instead of after v1.1.0 changes the timing of intent Q10's answer (spec Q9).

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

9. EGM review: should the OnePlus keep the debug build until item 31 is done, then move to the release build with an
   export first, so a phone still takes debug-signed builds? Recommendation: yes. It changes the timing of intent Q10.
   **Answer (owner, 2026-12-24):** yes.
10. EGM review: should you type the ten NFR-7 test messages yourself, with the script only killing the app, rebooting
    and cutting the network, because PRD principle 6 is "No automation, ever"? Recommendation: yes.
    **Answer (owner, 2026-12-24):** yes.
11. EGM review: should `libc++_shared.so` be stripped or linked statically first, with the Rust library compressed only
    if the APK is still over 45 MB? Recommendation: yes. It changes the order in spec Q1.
    **Answer (owner, 2026-12-24):** yes.
12. EGM review: should the app get the measuring marks nobody sees (fully drawn, a trace section for first bubbles, a
    profileable release manifest, item 29's crash handler passing crashes on, a debug-only bridge entry point)?
    Recommendation: yes.
    **Answer (owner, 2026-12-24):** yes.
13. EGM review: should you check for a free linked-device slot before the soak, a soak day count when ZapFast is the
    app you read and answer in, v1.1.0 be tagged on the soaked commit, and smaller soak defects go into v1.1.1 unless
    you choose otherwise? Recommendation: yes.
    **Answer (owner, 2026-12-24):** yes.

## Revisions

- 2026-12-24: the owner's answers recorded (yes to all eight).
- 2026-12-24: EGM review (stages 5 to 8, reports git-ignored in `egm/spec/`): five escalated points answered by the
  owner as spec Q9 to Q13 (yes to all), and the 22 fixes applied with the owner's yes: two phone conditions, the
  install-time guard, the NFR table, the bridge test in `core:bridge`, the part 2 order, the soak and log-audit rules,
  the version from the tag, and the acceptance rows.
- 2026-12-24: accepted by the owner.
