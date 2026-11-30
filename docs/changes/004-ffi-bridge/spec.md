# Spec: the app starts the core and shows its link status

**Status:** Accepted (owner, 2026-11-30)
**Triage:** [TR-025](../../triage.md) · **Intent:** [intent.md](intent.md) · **Written:** 2026-11-30
**From:** [PRD §13 M0](../../../PRD.md#13-milestones-and-release-plan), [F-SEC-8, F-ONB-4](../../../PRD.md) · [TRD](../../../TRD.md) §4.4, §5, §6.2, §6.3, §10, §11.1, §12.1, §12.2, §12.4, §15 · [build order](../../README.md#build-order) item 3
**Modules:** [10 Platform](../../system-review/10-platform.md)
**EGM review:** spec 2026-11-30: 1 blocker, 16 major, 14 nit; 29 fixed, 1 contested, 0 escalated, 2 declined

<!-- Status becomes: Accepted (owner, YYYY-MM-DD) | Superseded by change NNN.
     EGM review becomes the result line written by the egm-gate skill, or: skipped (role, YYYY-MM-DD): reason.
     It must be one of those two before the status is Accepted.
     Behaviour as a user or caller sees it. How to build it belongs in plan.md. -->

## Summary

The app starts the real ZapFast core when it opens, with the archive key kept by the Android Keystore, and shows a
plain screen with the core's link status. On that screen the owner can type their own phone number to request a
pairing code, which is shown but not used. CI starts the real core on the emulator, offline, and checks that a link
status arrives.

## What was found before writing this (2026-11-30)

Read in the core at `a554246` (`core/zapfast`), whatsapp-rust at `719f294`, and the core's Android dependency tree:

- **Starting and stopping:** `Backend::spawn(AccountDirs, Waker)` starts the core's own threads; the caller then
  hands it a startup permit, and only then does it open the archive. Commands go in with `send`; events come out of
  `poll()`, and the `Waker` is called when there are new ones. `wait_for_shutdown(deadline)` returns false when the
  core was still busy at the deadline (TRD §5.1's `shutdown(deadline_ms) -> bool`).
- **Link status** (`Event::Link`): `Starting`, `Unlinked { qr, pair_code, pairing_phone }`, `Connecting`,
  `Connected`, `Disconnected { reason }`, `LoggedOut`, `Failed(reason)`. At start the core opens the archive; if
  that fails (for example no key store) it sends `Failed` and waits. Otherwise it starts the WhatsApp client and
  sends `Connecting` before touching the network, so an offline emulator still sees a link status.
- **Pairing:** `PairWithPhone(number)` sends `Unlinked` with the number, then `Unlinked` with the code when
  WhatsApp answers. Failures come as `Event::Error`: "Could not link by phone number: …", or "Not connected to
  WhatsApp yet" before the client exists. Each request also pushes a "link a device" notification to the phone that
  owns the number (whatsapp-rust's default), naming the platform in a canonical form such as `Linux`.
- **The archive key** is made by the core, never by the app: `archive/encryption.rs` `key_from_entry` creates one
  only when no encrypted archive exists. With an encrypted archive and no stored key, a stored key of the wrong
  length, or any other store error, it refuses and leaves the archive unchanged.
- **Logs:** the core's library code logs no number, code or QR; whatsapp-rust logs "Pair code generated" without the
  code. Upstream's `fastframe-log` offers a logger with pluggable redaction (TRD §12.4).
- **What needs Android's runtime handle (TRD §4.4 `[VERIFY@M0]`):** the audio stack (`cpal`, through
  `ndk-context`), and `reqwest`'s TLS verification (`rustls-platform-verifier`, which on Android needs the runtime
  handle and an app context). `reqwest` serves link previews only. The WhatsApp connection itself uses `ureq` and the
  core's transport with the bundled `webpki-roots`, so linking needs neither.
- **The name on the phone's Linked devices list** is the core's own, `ZapFast (<host name>)`; the core takes no name
  from outside (TRD §5.1's `CoreConfig.device_name` has nothing to set yet). Only a linked device shows it.

## What will change

- **The bridge.** `zapfast-ffi` (Rust, with UniFFI-generated Kotlin bindings loaded through JNA; TRD §5) gains the
  core. It exposes starting and stopping the core, one command, `PairWithPhone`, and two events, `Link` and
  `Error`. Every other core command and event is listed in its mapping as not exposed, so `Unlink`, `Relink` and the
  rest cannot be sent from the app, and a new core variant stops the build until it is listed (TRD §5.2).
- **One owner of the core.** The app holds a single `CoreBridge` (TRD §6.3). Its `start()` starts the core off the
  main thread and does nothing if the core is already running. Its state (`Stopped`, `Starting`,
  `Running(<link status>)`, `Failed(<reason>)`) collects the core's events from before the core starts and keeps the
  latest, so a rotated, reopened or returning screen shows the current status, never a stale one. Events reach it in
  order and none are dropped: while the app is slow they wait in the core's own queue (TRD §5.5). The screen reads that state as the
  app's own types through `core:data`, never the generated ones. While the process lives, reopening, rotating or
  returning to the app starts no second core.
- **Where the data lives.** The core's files are in the app's private `files/zapfast` and `cache/zapfast` (TRD
  §12.1).
- **The archive key.** The core makes the key; the app only keeps it, through a key store backed by the Android
  Keystore key `zapfast_archive_wrap` (AES-GCM, 256-bit, usable without the user present), in
  `noBackupFilesDir/keys/<service>-<user>.enc` (TRD §12.2). A fresh install creates the Keystore key on first start;
  later starts read the same stored key.
- **The status screen** (plain Material 3, the app's only screen for now) shows one status line:

  | Event or app state | Shown |
  |---|---|
  | `Stopped` (not started yet) | `Not started` |
  | `Starting` | `Starting…` |
  | `Unlinked` | `Not linked` |
  | `Connecting` | `Connecting…` |
  | `Connected` | `Connected` |
  | `Disconnected { reason }` | `Disconnected: <reason>` |
  | `LoggedOut` | `Logged out` |
  | `Failed(reason)`, or the library or start failed | `Failed: <reason>` |

- **Pairing code request.** Below the status: a field labelled `Phone number with country code` (digits only, as
  `911234567890`) and a button `Request pairing code`, enabled when the field holds 8 to 15 digits and no request is
  pending. While a request is pending the line under the button reads `Requesting…`. The code shown is the
  `pair_code` of the latest `Unlinked` event: `Pairing code: <code>` (8 characters, PRD F-ONB-4), with the line
  `Test only: do not enter this code on your phone.` A later `Unlinked` without a code (a new QR) leaves the shown
  code in place; a new request replaces it. The core's error messages appear under the button. The QR is not shown
  (item 6).
- **Logs** from the core and the bridge go to Android's log through `android_logger` with upstream's
  `fastframe-log` redaction (TRD §12.4), at Info in release and Debug in debug builds. They never contain phone
  numbers, pairing codes, QR or pairing payloads, JIDs or keys (PRD F-SEC-8).
- **Generated code:** the Kotlin bindings are generated by the core build (`scripts/build-core.sh`) into a
  git-ignored folder, as the native libraries already are (TRD §5.6). CI's `android` job gets them from the
  `core-artifacts` upload, as it gets the libraries; locally, the core build runs before Gradle.
- **CI:** the `rust` job builds the bridge with the core and runs the core's own tests
  (`--no-default-features --features core`), as TRD §11.1 describes; change 003's separate `core.yml` is removed. A
  new instrumented-test job runs the real-core smoke test on an x86_64 API 35 emulator with networking off (TRD
  §10), on pull requests that touch `rust/`, `core/`, `scripts/`, `.gitmodules`, `.github/workflows/`,
  `android/gradle/`, `android/build-logic/`, the bridge or app modules, and on every push to `main` (Question 1).
  The smoke test runs in the bridge module's instrumented tests, in a process where the app does not start a core.
- **Docs:** TRD §4.4's two `[VERIFY@M0]` answers and the Concerns below; `CLAUDE.md`'s instrumented-test row and,
  in its Build row, that the core build comes first; the platform review; PRD F-ACT-3's copied-text format and
  F-CON-1's contact-name order, read from the core, with a changelog line (Question 2).

## What will not change

- **The core:** no change to the fork is expected (the core already accepts an installed key store and a waker).
  If one turns out necessary, it goes by pull request inside the fork, as in change 003.
- **Linking:** nothing links. The code is shown and never entered on the phone during this item (owner,
  2026-11-30). Linking, the QR, the welcome and permission screens are item 6.
- **The connection service:** the core runs while the app process runs; starting it from a foreground service, on
  boot and after updates, is item 5. Closing the app from Recents stops it.
- **Look:** plain Material 3, not judged against `docs/design/` (no design file covers this screen); `ZapTheme` is
  item 4 and the onboarding screens replace this one in item 6.
- **Audio, link previews, media:** not reachable from the app; only `PairWithPhone` goes in.

## Rules and edge cases

- **Only the owner's own number.** During hands-on checks the owner types their own number on the device
  themselves (owner, 2026-11-30); a request is never made for any other number, made-up or not. Screenshots are
  taken before a number is typed and never press the button. The number never goes into a file, a log or a
  document.
- **No default key store, ever.** If the Keystore cannot create or use its key, the core gets no key, the status
  shows `Failed: …`, and the archive is not opened. Nothing is written in plain form (change 003's rule).
- **Lost Keystore key** (device reset or key invalidated) with an existing archive: the stored key cannot be read,
  the core refuses to open the archive (`key_from_entry`) and the status shows `Failed: …`; nothing is written to
  the store. The "Archive key lost" screen and starting over are item 6's.
- **Start failure:** if the native library does not load or the core fails to start, the status shows
  `Failed: <reason>` and the app does not crash. Starting happens off the main thread.
- **The number field:** keeps digits only (spaces, `+`, dashes, letters and other characters typed or pasted are
  dropped) and takes at most 15; the button stays disabled below 8.
- **Requesting before the core is connected:** the core's `Not connected to WhatsApp yet` appears; nothing else
  happens.
- **Offline:** the status stays `Connecting…` or shows `Disconnected: …`; a request shows the core's error.
- **Core failure while running:** the status shows `Failed: <reason>`; the app does not crash and does not retry on
  its own in this item.
- **Home:** Android may freeze or end the process while the app is in the background; on return the status shows
  the current state, or the core starts again. Keeping it alive is item 5.
- **App killed or crashed:** the core stops with the process; the next start opens the same archive with the same
  key.

## Alternatives considered

- **Start the core from the foreground service now** (TRD §6.3): it is item 5's job (start on boot, keep running);
  doing it here would build half of item 5 without its watchdog and notification. `CoreBridge.start()` stays the
  one entry point, so item 5 only changes who calls it.
- **Show the QR as well:** item 6 designs both linking screens; a pairing code proves the same round trip (a
  command in, events out, a reply from WhatsApp) with less screen work.
- **Link status only, no pairing request:** proves events out but not commands in; TRD §15's M0 list asks for the
  code.
- **A store that keeps the key in app files without Keystore** for now: simpler, but it writes the archive key in
  plain form, which the rules forbid.

## Risks and limits

- **Real WhatsApp traffic from the OnePlus:** the app connects as an unlinked companion. Each pairing request
  pushes a "link a device" notification to the owner's phone, and many requests in a row may get the number
  rate-limited by WhatsApp; hands-on checks request a code at most three times in a run, and the button waits for
  each reply.
- **Keystore on the two phones:** TEE-backed keys behave differently between vendors; creating, reading and
  surviving a restart are checked on the OnePlus and the emulator in this item, on the Moto before release.
- **Unconfigured TLS for link previews:** `reqwest`'s platform verifier is not given the runtime handle in this
  item. Nothing reaches it (link previews are not exposed); see Concerns.
- **Library size:** JNA and the core make the debug APK larger; the size is recorded in `build.md`.

## Acceptance criteria

| ID | When | Then | Checked by |
|---|---|---|---|
| AC-1 | `cargo test -p zapfast-ffi` and `cargo clippy` run in WSL and CI | Tests pass, including that `PairWithPhone`, `Link` and `Error` map both ways; the mapping has no catch-all arm (`clippy::wildcard_enum_match_arm` denied in it) | `cargo test`, `cargo clippy` output |
| AC-2 | The core build runs | The bridge library and its Kotlin bindings come out for arm64-v8a and x86_64; `git status` shows no generated file | build output, `git status` |
| AC-3 | CI runs on a pull request touching the bridge | The `rust` job runs `cargo test --no-default-features --features core` in `core/zapfast` and builds the bridge with the core; `core.yml` no longer exists; the instrumented job's `paths` filter is the list above | CI run, workflow file |
| AC-4 | The smoke test runs on the x86_64 API 35 emulator | It first asserts no network is active; it loads the real library, starts the core with a test key store in a temporary folder, receives `Connecting` within 60 s and no `Failed`, and shutdown returns true within 10 s | instrumented test |
| AC-5 | The Keystore store is used: set, get, delete, get again; and with an existing archive and a stored key that cannot be read | It returns what was set and nothing after delete, the file on disk does not contain the secret; in the second case the status shows `Failed: …` and nothing is written to the store | instrumented tests |
| AC-6 | The debug app is installed fresh on the OnePlus and opened | The status goes from `Starting…` to `Connecting…` to `Not linked` (seen on screen; the order confirmed in the log) | hands-on, `build.md` |
| AC-7 | The owner types their own number and presses `Request pairing code` | `Requesting…`, then `Pairing code: ` and an 8-character code within about 30 s; the code is not entered on the phone | hands-on |
| AC-8 | The app is closed from Recents and opened again | The core starts again with the same archive, no new key is stored, the status reaches `Not linked` | hands-on; the key file's timestamp |
| AC-9 | Android's log is read after AC-6 to AC-8 | It contains none of: the number with or without its country code, the code, a QR payload | `adb logcat -d` searched for each |
| AC-10 | The screen is rotated, and the app reopened from the launcher, while the core runs | The status shows the current state and the log shows one core start (one `zapfast-backend` thread start) | hands-on |
| AC-11 | `CoreBridge`'s state changes, driven by `FakeCoreBridge` with link states only (JVM tests) | The screen's line follows the table above, including `Failed: <reason>`; the field keeps digits only, 8 to 15; the button is disabled while a request is pending | JVM unit tests |
| AC-12 | The existing checks run | Lint, unit tests and the debug build pass; only `core:data`, `service` and `core:media` depend on `core:bridge` | `gradlew` output, build files |
| AC-13 | The TRD is updated | §4.4's two `[VERIFY@M0]` items carry their answers, and the Concerns below are recorded | TRD diff |
| AC-14 | The PRD is updated | F-ACT-3 and F-CON-1 state the format and the order as the core has them, without `[VERIFY@M0]`, and a changelog line names this change | PRD diff |

## Concerns

- **TRD §4.4 was wrong about TLS:** it assumed bundled certificate roots everywhere. `reqwest` (link previews)
  verifies through the platform on Android and needs the runtime handle and an app context. Recorded in the TRD
  (AC-13); the item that brings link previews decides how (initialise the verifier, or a fork change to bundled
  roots).
- **TRD §5.1's `CoreConfig.device_name`** has nothing to set: the core names itself `ZapFast (<host name>)`.
  Assumption, unchecked: on Android that is "ZapFast (localhost)". Item 6 (linking) decides whether a fork change
  sets the name.
- **TRD §6.3** starts the core from the foreground service; here the app starts it until item 5 (build order).
- **The key store's `get`** cannot yet tell "nothing stored" from "cannot be read now". Safe here, because the core
  refuses either way, but item 6's "start over" must not be offered after a passing failure; item 6 decides the
  contract (TRD §5.1).
- **TRD §15's M0 list, not met here:** `ZapTheme` (item 4); the release APK size (item 8, the release pipeline;
  the debug size is recorded here); every `[VERIFY@M0]` (TRD §5.3, §5.4: the items that use those commands); and
  §11.1's instrumented job on every pull request, narrowed by Question 1.

## Questions for the owner

1. The real-core smoke test needs an emulator in CI, about 10 minutes per run. Should it run on every pull
   request, or only on pull requests that touch `rust/`, `core/`, `scripts/`, the bridge or app modules, and on
   every push to `main`?
   **Answer (owner, 2026-11-30):** Only when relevant: pull requests touching `rust/`, `core/`, `scripts/`, the
   bridge or app modules, and every push to `main`. (The EGM review added `.gitmodules`, `.github/workflows/`,
   `android/gradle/` and `android/build-logic/` to the paths, owner 2026-11-30.)
2. PRD F-ACT-3 (the copied-text format) and F-CON-1 (the contact-name order) are `[VERIFY@M0]` reads from upstream.
   May I read them from the core and write them into the PRD, with a changelog line, in this change?
   **Answer (owner, 2026-11-30):** Yes: read them from the core and write them into the PRD, with a changelog
   line.

## Revisions

- **2026-11-30 (owner, while planning):** TRD §5.5 says a slow consumer slows the core down. The core's event
  queue has no limit, so a slow app makes events wait in memory instead; none is dropped either way. "One owner of
  the core" now says so; bounding the queue would need a fork change for no gain here.
