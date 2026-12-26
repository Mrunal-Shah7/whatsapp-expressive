# Hands-on testing

_How a change is checked in the running product, by Claude or a person. Checklists are in
[system-review/checklists/](system-review/checklists/README.md); each run is logged in [runs/](runs/README.md).
**Nothing is built yet** (2026-11-29): this page says what the TRD plans and what this machine can do today._

## What it is

The app runs on the **OnePlus Nord CE 4**, the main test and acceptance device, over wireless adb for hands-on checks
and by USB cable for the instrumented tests (`scripts/phone-tests.ps1`). There is no local emulator: it was removed to
save memory and disk (TR-032, owner, 2026-12-07); CI still runs the instrumented tests on its own x86_64 emulator (TRD
§11.1). Since 2026-12-26 the **Moto Edge 40 Neo** takes turns with it (owner): use the phone that is connected, or the one
not used last, and say in the build note which phone a result is from. The Moto also gets a full pass before each release
(PRD §12, §14.1; owner, 2026-11-29). Automated tests use `FakeCoreBridge`, which never talks to WhatsApp. Hands-on checks of real messaging run
on the owner's main account (owner's choice, 2026-11-29) within the safety rules in `../CLAUDE.md`.

What Claude can do once there is a build: drive the OnePlus through two MCPier servers, `adb-mcp` (the UI tree, taps
by text, logs, app state; owner, 2026-12-12) and `scrcpy-mcp` (screen mirroring and gestures; called `android` until
2026-12-12), and fall back to `adb` (install, `adb shell input`, `uiautomator dump`, `adb exec-out screencap -p`,
`adb logcat`). What it cannot do: scan a QR with another phone, type the pairing code on the
primary phone, hold a phone to the ear, judge call audio, or feel haptics.

## Tools

| Need | Tool | Note |
|---|---|---|
| Acting (click, type) | `adb-mcp`: `tap_on_text`, `tap_element`, `wait_for_text`, `run_sequence` (several steps in one call), `press_key`, `long_press`; `scrcpy-mcp` for gestures; `adb shell input tap/text/swipe/keyevent` as fallback | Tap by text or resource id rather than by coordinates. `adb` 1.0.41 is installed (scrcpy's copy and the SDK's). Check with MCPier's server list that both servers are ready before a run |
| Looking (screenshot, page text, UI tree) | `adb-mcp`: `describe_ui`, `screenshot`, `start_screen_record`/`stop_screen_record`, `set_status_bar` (demo mode for clean images), `stay_awake`; scrcpy 3.3.3 to watch live | Compare screens with `docs/design/screens/`. `describe_ui` sees only what is on screen: scroll for what is below |
| Logs and crashes | `adb-mcp`: `clear_logcat`, `logcat` (`since="2m"`), `start_logcat_capture`/`stop_logcat_capture` with a filter, `last_crash` | Read them in the same step as the screenshot; most bugs show there first. Search the capture for the owner's marker text, digit runs of 10 or more, `@s.whatsapp.net`, `@lid` and the QR prefix (F-SEC-8). Release builds log no message content |
| App state | `adb-mcp`: `app_state`, `get_app_details`, `list_packages`, `install_app`, `launch_app`, `stop_app`, `grant_permission`/`revoke_permission` (ZapFast's debug build only) | `render_stats` reports frame jank and view counts, for the performance items |
| Database | None | The archive is SQLCipher inside the app sandbox; it is not opened by hand. Check state through the UI and logs |

**`adb-mcp` tools that are off limits** on the OnePlus unless the owner asks for that action in that run:

- `run_instrumented_tests`: it runs the device tests on an online phone. They run only through
  `scripts/phone-tests.ps1`, which takes the phone offline first (TRD §10).
- `clear_app_data` and `uninstall_app` on ZapFast: they delete the archive and the Keystore key, which unlinks the
  account (CLAUDE.md, Safety).
- `set_device_lock` and `clear_device_lock` (the owner's lock screen), `set_battery` (fakes the battery state), and
  `connect_wireless` (wireless adb drops when Wi-Fi goes off).
- `input_text` for the owner's phone number or the pairing code: the owner types those.

Not used: its Gradle tools (`gradle_build`, `build_and_run`, `run_unit_tests`, `get_coverage_report`), which repeat
`gradlew` outside the one-heavy-job rule; the emulator-only tools (there is no local emulator); and the Expo and
React Native tools.

## Set up once

Use the SDK's `adb` (`D:\AppData\AndroidStudio\Sdk\platform-tools\adb.exe`): scrcpy ships its own older copy, and
the two restart each other's server ("daemon not running; starting now") and leave the device "offline" (TR-002).
Installed 2026-11-29 (TR-021): SDK Platforms 37.0 and 37.1 in `D:\AppData\AndroidStudio\Sdk`. The emulator, its
AVD `zapfast_api35` and the x86_64 system image were deleted on 2026-12-07 (TR-032). For real-account checks, the
debug build linked by the owner (pairing code or QR).

**Instrumented tests on the phone** (`.\scripts\phone-tests.ps1`, from the repository root): the phone is attached
by USB cable, because Wi-Fi goes off and would cut wireless adb. The script switches on airplane mode and turns Wi-Fi
and mobile data off, waits until `ping` fails, runs the instrumented tests of `core:bridge`, `core:data`, `core:media` and the service, reads their
result files, then restores airplane mode, Wi-Fi and data to what they were and stops Gradle. The tests install their
own packages; the debug app, its archive and its key are not touched. `core:data`'s save files named `zapfast-device-test` to the
phone's shared folders and delete them again. The phone has no calls or data for about 3
minutes, so tell the owner first. Ask the owner to switch off any VPN (WireGuard) for the run: an always-on VPN
stays "connected" in airplane mode, so the tests' offline check sees a network and fails four of them (change 019).
The script does not switch it back on; tell the owner when the run is over.

**Motion on made-up data** (change 023): the debug app has a sample host that only adb can open. It shows real screens
on the design's sample chats and never touches the account: `adb shell am start -n
com.xenostar.zapfast/.sample.SampleHostActivity --es page chats` (or `conversation`, `group`, `link`, `viewer`,
`player`, `motion`). With `--es do <event>` instead of `--es page`, something happens in the open chat: `message`, `three`,
`own`, `react`, `preview`, `fail`, and in `group` also `typing` (change 025); on the chat list `chat-near`,
`chat-first`, `chat-far` (a chat gets a message), `chat-read`, `chat-gone` and `chat-ten` (change 026). The page
`onboarding` (change 027) runs from Welcome to the chats: by hand it goes on by itself after "Get code"; by adb with `code`,
`expire`, `renew`, `qr`, `linked`, `synced` and, on the chats, `unlinked`. `.\scripts\motion-phone.ps1 -Out <folder>` records every motion from it, at normal speed and with animations
off, with the phone in airplane mode; it puts airplane mode, Wi-Fi, mobile data and the animation speed back. Watch
each recording before sending it. Haptics can be counted without feeling them: `adb shell dumpsys vibrator_manager`
lists what ZapFast played.

**Scrolling and tabs** (changes 025 and 026): `.\scripts\scroll-phone.ps1` counts late frames in the real app. It types
and sends nothing. Single runs vary by several points, so use its averages only.

| `-What` | What it does | Builds | Time |
|---|---|---|---|
| `chat` (default), `-Chat You` | scrolls the owner's own chat, found by its name and checked once open | `-Before`, `-After` | about 9 minutes |
| `list` | scrolls the chat list; at most 1 % late | `-After` | about 2 minutes |
| `tabs` | goes through the four tabs; at most 2 points more than before | `-Before`, `-After` | about 5 minutes |

Add `-Compile` for release builds: see the next paragraph.

**Made-up screens at the release's speed** (change 027): a debug build drops frames, and the sample host is in debug builds
only. For the owner's trial, add these lines at the end of `android/app/build.gradle.kts`, build the release as below, and take
them out again before the next commit (CI refuses a release with the host in it). Install the normal release afterwards.

```kotlin
android.sourceSets.getByName("release") {
    kotlin.srcDir("src/debug/kotlin")
    res.srcDir("src/debug/res")
    manifest.srcFile("src/debug/AndroidManifest.xml")
}
dependencies { "releaseImplementation"(project(":core:samples")) }
```

**A build the owner judges** (TR-064): the release build, never a debug one (about a fifth of its frames come late), and
compiled, because Android runs a fresh install uncompiled until the phone has been idle and charging:

1. `.\gradlew :app:assembleRelease`, then `zipalign` and `apksigner` (`$env:ANDROID_HOME\build-tools\<version>`) with the
   ordinary debug key, so the installed app's data stays.
2. `adb install -r <signed apk>`
3. `adb shell cmd package compile -m speed -f com.xenostar.zapfast`; `adb shell dumpsys package dexopt` then says
   `status=speed` for it.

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
