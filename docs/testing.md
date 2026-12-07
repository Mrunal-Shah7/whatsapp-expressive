# Hands-on testing

_How a change is checked in the running product, by Claude or a person. Checklists are in
[system-review/checklists/](system-review/checklists/README.md); each run is logged in [runs/](runs/README.md).
**Nothing is built yet** (2026-11-29): this page says what the TRD plans and what this machine can do today._

## What it is

The app runs on the **OnePlus Nord CE 4**, the main test and acceptance device, over wireless adb for hands-on
checks and by USB cable for the instrumented tests (`scripts/phone-tests.ps1`). There is no local emulator: it was
removed to save memory and disk (TR-032, owner, 2026-12-07); CI still runs the instrumented tests on its own x86_64
emulator (TRD §11.1). The **Moto Edge 40
Neo** gets periodic full passes, and one before each release (PRD §12, §14.1; owner, 2026-11-29). Automated tests use `FakeCoreBridge`, which never talks to WhatsApp. Hands-on checks of real
messaging run on the owner's main account (owner's choice, 2026-11-29) within the safety rules in `../CLAUDE.md`.

What Claude can do once there is a build: drive the OnePlus through the scrcpy MCP server (Android) reached via MCPier
(owner, 2026-11-29), and fall back to `adb` (install, `adb shell input`, `uiautomator dump`, `adb exec-out screencap
-p`, `adb logcat`). What it cannot do: scan a QR with another phone, type the pairing code on the
primary phone, hold a phone to the ear, judge call audio, or feel haptics.

## Tools

| Need | Tool | Note |
|---|---|---|
| Acting (click, type) | scrcpy MCP server via MCPier; `adb shell input tap/text/swipe/keyevent` as fallback | `adb` 1.0.41 is installed (scrcpy's copy and the SDK's). Check with MCPier's server list that the scrcpy server is connected before a run |
| Looking (screenshot, page text, UI tree) | `adb exec-out screencap -p`, `adb shell uiautomator dump`, scrcpy 3.3.3 | Compare screens with `docs/design/screens/` |
| Logs | `adb logcat` filtered to the app's tags | Read them in the same step as the screenshot; most bugs show there first. Release builds log no message content (F-SEC-8) |
| Database | None | The archive is SQLCipher inside the app sandbox; it is not opened by hand. Check state through the UI and logs |

## Set up once

Use the SDK's `adb` (`D:\AppData\AndroidStudio\Sdk\platform-tools\adb.exe`): scrcpy ships its own older copy, and
the two restart each other's server ("daemon not running; starting now") and leave the device "offline" (TR-002).
Installed 2026-11-29 (TR-021): SDK Platforms 37.0 and 37.1 in `D:\AppData\AndroidStudio\Sdk`. The emulator, its
AVD `zapfast_api35` and the x86_64 system image were deleted on 2026-12-07 (TR-032). For real-account checks, the
debug build linked by the owner (pairing code or QR).

**Instrumented tests on the phone** (`.\scripts\phone-tests.ps1`, from the repository root): the phone is attached
by USB cable, because Wi-Fi goes off and would cut wireless adb. The script switches on airplane mode and turns Wi-Fi
and mobile data off, waits until `ping` fails, runs `core:bridge`'s and the service's instrumented tests, reads their
result files, then restores airplane mode, Wi-Fi and data to what they were and stops Gradle. The tests install their
own packages; the debug app, its archive and its key are not touched. The phone has no calls or data for about 3
minutes, so tell the owner first.

## Before each run

- Check which build is installed and whether it uses `FakeCoreBridge` or the real core. A real-core build talks to
  WhatsApp for real; there is no test server.
- Agree with the owner which chats the run may write to. Nothing is sent to other people.
- Note every setting the run will change (app settings, account privacy, mute, archive, pins).

## During the run

- One checklist row at a time: do, look, read the logs, record the result.
- Record what was seen (the text, the count, the state), not "works".
- A row that cannot be done is `blocked` with what is needed, never skipped.
- Something wrong outside the checklist is noted in the run log and gets a triage line.
- Screenshots of real chats stay out of the repository; describe what was seen instead.

## After the run

- Put back every setting changed. Remove the messages the run sent (delete for everyone where allowed) and check
  they are gone.
- Write the run log, add its line to the index, open triage lines for failures, update the system review
  ([observed] marks, "Not yet checked").
- Stop what was started (Gradle daemons, WSL, logcat, scrcpy), or say in the handover that it is still running.

## Who does each row

| Mark | Who |
|---|---|
| P | Claude, through the app's interface (`adb` input and UI tree) |
| A | Claude, through logs or `adb shell` |
| D | Claude, by reading the database: not available (encrypted archive) |
| YOU | The owner: linking, a second device, calls, the ear and proximity sensor, look and feel, the soak |

## Limits

- No real-account checks in CI; only `FakeCoreBridge` (TRD §10).
- Calls, audio routing, Bluetooth, proximity and haptics need the owner.
- Background delivery, Doze and battery (NFR-5, NFR-6) need overnight runs on the real phones.
- Performance numbers (NFR-1 to NFR-4) need the physical reference phones.
- Each limit is a standing "Not checked" in build notes until someone checks it by hand.
