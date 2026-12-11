# Spec: the connection stays alive in the background

**Status:** Accepted (owner, 2026-12-02)
**Triage:** [TR-028](../../triage.md) · **Intent:** [intent.md](intent.md) · **Written:** 2026-12-02
**From:** [PRD §9.14](../../../PRD.md#914-notifications-and-background-not) F-NOT-1, F-NOT-2, F-NOT-8; [PRD §6](../../../PRD.md#6-locked-decisions-decision-log) D-12; [PRD §15](../../../PRD.md#15-risks-and-mitigations) R-1, R-3, R-9 · [TRD](../../../TRD.md) T-04, T-14, §4.4, §6.3, §7.1, §7.2, §14 · [DESIGN.md](../../design/DESIGN.md) §11 SystemNotifs · [build order](../../README.md#build-order) item 5
**Modules:** [08 Notifications and system](../../system-review/08-notifications-and-system.md), [10 Platform](../../system-review/10-platform.md)
**EGM review:** spec 2026-12-02: 1 blocker, 25 major, 10 nit; 29 fixed, 1 contested, 5 escalated, 1 declined

<!-- Status becomes: Accepted (owner, YYYY-MM-DD) | Superseded by change NNN.
     EGM review becomes the result line written by the egm-gate skill, or: skipped (role, YYYY-MM-DD): reason.
     It must be one of those two before the status is Accepted.
     Behaviour as a user or caller sees it. How to build it belongs in plan.md. -->

## Summary

WhatsApp sends a linked companion no push messages, so ZapFast hears of a message or a call only while its own
connection is open ([intent](intent.md)). Once the account is linked, a foreground service keeps that connection
open with the app closed, after a restart and after an update, reconnects when the network comes back or changes,
and tells the owner when it cannot reach WhatsApp; before linking it runs only while ZapFast is on screen. A silent
notification shows the connection's state, and the hands-on run links the owner's test phone to their account.

## Words used here

- **The core:** the Rust WhatsApp client this app is built on (`core/zapfast`, the owner's fork of ZapFast). It keeps
  the connection, the archive and the keys.
- **The bridge:** the layer through which the app starts, stops and commands the core (`rust/zapfast-ffi` and
  `core:bridge`). Its own run state is `CoreState`: `Stopped`, `Starting`, `Running(<link status>)`, `Failed`.
- **The link status:** what the core reports about its WhatsApp link: `Starting`, `Unlinked`, `Connecting`,
  `Connected`, `Disconnected`, `LoggedOut`, `Failed`.
- **The archive:** the encrypted store on the phone that holds the owner's messages, whose key the Android Keystore
  guards.
- **The primary phone:** the owner's phone that holds the WhatsApp account; ZapFast is linked to it as a companion.
  **The OnePlus:** the owner's test phone that runs ZapFast (OnePlus Nord CE 4, crDroid).
- **A usable network:** Android's default network for this app has internet, Android has validated it, and
  Android does not block it for this app (Data Saver, restricted background data). A Wi-Fi behind a sign-in page,
  one marked "no internet", or a blocked one is not usable.
- **Linked:** ZapFast remembers whether the account is linked (below). It counts as linked from the first
  `Connected` until the core reports `Unlinked` or `LoggedOut`.
- Build-order items named here: item 4 (design system, built in a parallel session that shares the devices),
  item 6 (onboarding and linking), item 7 (chat list), item 16 (message notifications), item 28 (settings, unlink
  and relink), item 29 (empty, error and offline states), item 30 (hardening and the battery soak).

## What was found before writing this (2026-12-02)

Read in the core at the submodule's commit, the bridge and the app:

- **Who starts the core today:** `ZapFastApplication.onCreate` calls `LinkRepository.start()`, so the core starts
  with every process and lives as long as Android keeps the process.
- **The bridge exposes one command,** `PairWithPhone`. The core's `Reconnect` exists: with a WhatsApp client it calls
  whatsapp-rust's `reconnect_immediately()` (drops the socket, connects again); without one it starts the client;
  while the archive could not be opened it tries to open it again. The core starts its client before it reads any
  command, so a `Reconnect` queued at start drops the first connection.
- **The core watches its own link** (`link_watch`, every 5 seconds while the phone is awake): a link reported
  connected that receives nothing for 2 minutes, or whose socket is gone, is reconnected. It also treats a gap of 30
  seconds or more between the wall clock and the clock that stops while the phone sleeps as "the machine slept", and
  reconnects. It skips that check only where the system reports a wake (Linux, Windows), not on Android, so on a
  phone it fires after nearly every sleep of 30 seconds or more: a screen-off phone would reconnect over and over.
- **Link statuses:**
  - `Unlinked` also follows spent QR codes: WhatsApp ends an unlinked session after six, and the core then starts a
    new client by itself, without limit (a new pairing session every few minutes). Before linking, a dead connection
    still reads `Unlinked` (TR-026).
  - `Disconnected { reason }` comes only after `Connected` or `Connecting`.
  - `LoggedOut` lasts an instant: when the primary phone removes the device (or after about 14 days without it,
    PRD R-9), the core clears the archive at once, reports `LoggedOut`, and starts a new client (`Connecting`, then
    `Unlinked`).
  - `Failed(reason)` has six causes: the archive could not be opened; the device store could not be opened; "Could
    not start WhatsApp"; a temporary ban ("WhatsApp has temporarily blocked this account"); an outdated client
    ("WhatsApp rejected this version of ZapFast"); and the bridge's own `CoreState.Failed` when the library does not
    load. In the ban and outdated cases a WhatsApp client exists, so a `Reconnect` would connect again.
- **Stopping:** `CoreBridge.shutdown(deadline)` has no caller. Its three known defects (platform review, Problems
  #4): events the core sends while stopping are dropped; after a stop that misses its deadline `CoreState` stays
  `Running`; if called on the main thread while the event thread waits to deliver an error, it hangs. After a missed
  deadline no new core can start in that process. While the core is not running, `send` reports "The core is not
  running" to the screen.
- **CI** runs the emulator job only for changes under the bridge, the app and the build, and runs only the bridge's
  instrumented tests.
- **The design** (`docs/design/screens/SystemNotifs-{dark,light}.png`): under the shade's "Silent" heading, one
  collapsed row: the `bolt` icon, then "ZapFast · Connected", where "ZapFast" is Android's app-name header and
  "Connected" the title.

## What will change

- **The connection service:** a `remoteMessaging` foreground service (TRD T-14: Android lets it run without a time
  limit and start at boot) owns the core. It starts the core when it starts, and the core lives as long as it does
  (TRD T-04). The app no longer starts the core when its process starts.
- **When it runs** (owner, 2026-12-02, question 1):
  - **Linked:** always. It starts when ZapFast's screen opens; after the phone restarts, once the owner has unlocked
    it for the first time (before that the archive key and the app's files cannot be read); after ZapFast is
    updated; and after Android ends the service or its process, Android starts it again (an assumption, checked by
    AC-16).
  - **Not linked:** only while ZapFast's screen is open. It starts when the screen opens and stops 60 seconds after
    the screen leaves the foreground, unless the screen comes back within the 60 seconds or the account becomes
    linked. A restart, an update or Android restarting the service does not start it, or stops it at once.
  - Starts at boot and after an update work only once ZapFast has been opened since it was installed (Android's
    rule for a never-opened app).
- **What ZapFast remembers:** one app preference (no secret): linked or not. Set on `Connected`; cleared on
  `Unlinked` or `LoggedOut`. Before the first `Connected` it reads "not linked".
- **The connection notification** (channel ID `connection`, name "Connection"; F-NOT-8): lowest importance (Android
  shows a foreground service's notification at low importance at least), silent, no badge; on the lock screen it
  shows its title. The first row that applies sets the title; there is no other text:

  | # | When | Title |
  |---|---|---|
  | 1 | `CoreState.Failed`, or link status `Failed` | Can't connect. Tap to open |
  | 2 | `LoggedOut` | Logged out |
  | 3 | `Connected` | Connected |
  | 4 | No usable network | Waiting for network |
  | 5 | `Unlinked` | Not linked |
  | 6 | Anything else (`Stopped`, `Starting`, `Connecting`, `Disconnected`) | Connecting… |

  The small icon is the filled `bolt`. Tapping the notification opens ZapFast's screen. "Connected", "Connecting…",
  "Not linked" and "Logged out" are the link screen's words; the screen's status line is unchanged and shows the
  reason for a failure, such as the ban.
- **Reconnect on network change** (owner, 2026-12-01 and 2026-12-02, questions 6 and 7):
  - The network present when the service starts is the starting point: no `Reconnect` for it.
  - One `Reconnect` each time a usable network appears after there was none, or a different network becomes the
    usable default (Wi-Fi to mobile data or back). None for changes on the same network (its address or signal).
  - Sent only while the core runs and the link status is `Connecting`, `Connected`, `Disconnected` or `Unlinked`:
    never in `Starting`, `Failed` or `LoggedOut`, or before the core runs.
  - Losing the usable network changes the title to "Waiting for network"; the core keeps its own retries.
- **The watchdog** (TRD §7.2):
  - The link is **down** while its status is `Connecting` or `Disconnected` without a break and a usable network is
    available. Times count only while the phone is awake.
  - After 2 minutes down, ZapFast sends a forced `Reconnect`; again at 4 and 6 minutes. If the link is not
    `Connected` 2 minutes after the third, that is the third failure: the failure notification shows and the
    watchdog forces nothing more.
  - `Connected` or a network change resets the count and lets it force again. The other statuses (`Starting`,
    `Unlinked`, `LoggedOut`, `Failed`) and the loss of the usable network pause it and reset the count.
- **The failure notification** (channel ID `errors`, name "Errors"; owner, 2026-12-01, question 5): default
  importance, alerts once. Title "ZapFast can't reach WhatsApp", text "Messages may be delayed. Tap to open."
  Tapping it opens ZapFast's screen and dismisses it. It disappears by itself on `Connected`. Once shown or
  dismissed, it is not posted again until the count has reset and three new failures follow.
- **Stopping the core** (when the unlinked service stops): the service stops the core off the main thread, with a
  10-second deadline. The core's events sent while it stops still reach the app, in order. A start that arrives while
  the core is stopping (the screen comes back) starts the core again once the stop finishes. If the stop misses its
  deadline, `CoreState` becomes `Failed` and the process ends itself once the service has stopped, so the next open
  starts in a fresh process with a fresh core. The service then removes its notification.
- **The core fork** (owner, 2026-12-02, question 9): on Android the core no longer treats a gap between its two
  clocks as a sleep. Its 2-minute silence check and lost-socket check stay. This is a pull request inside the fork, then this
  repository moves its submodule pointer.
- **The bridge** gains one command, `Reconnect`, and its stop changes so the events sent while stopping are
  delivered and a missed deadline leaves `CoreState` `Failed`, not `Running`.
- **The app's declared permissions** gain `FOREGROUND_SERVICE`, `FOREGROUND_SERVICE_REMOTE_MESSAGING`,
  `RECEIVE_BOOT_COMPLETED` and `POST_NOTIFICATIONS`. The last is declared but not asked for: onboarding asks
  (F-ONB-2, item 6). The battery-optimisation exemption is neither declared nor asked for (F-ONB-3, item 6).
- **If Android refuses to start the service in the foreground** (a background-start rule): ZapFast logs it and
  stops the service without crashing; the next screen open starts it.
- **The link screen** drops its line "Test only: do not enter this code on your phone." (owner, 2026-12-02,
  question 8). The rest of the screen is unchanged.
- **Logs** (logcat, tag `zapfast`): the service logs its start and stop and why, the network becoming usable or not,
  each `Reconnect` it sends and why (network change, watchdog forced reconnect 1 to 3), and the failure notification
  shown or cleared. No message contents, phone number, JID, key, pairing code, QR payload, network name or IP
  address.

## What will not change

- **Onboarding, the link states on screen and the link screen's layout** (item 6), apart from the "Test only" line.
  The screen still shows the core's status line, the number field and the code. "Waiting for network" appears only
  in the notification here; the chat list's connection subtitle is item 7's.
- **TR-026** stays item 6's (owner, 2026-12-01, question 6): before linking, a dead connection still reads "Not
  linked" on screen. A network change sends `Reconnect`; whether that revives it is not promised.
- **Asking for permissions** (notifications, battery exemption) is item 6's. Without the notification permission
  the service still runs; its notifications are hidden.
- **Message notifications, inline reply, wake locks for processing messages** (item 16). Once linked, messages
  reach the archive silently; nothing notifies.
- **Presence:** the core announces "online" only when told (`SetOnline`), and nothing tells it, so the owner never
  shows online through ZapFast (expected to leave the primary phone's notifications as they are; not checked here).
- **Unlink, relink, wipe, a stop switch** (items 6 and 28). Android's own controls can still stop ZapFast (see
  "Rules").
- **What a logout does to the archive:** the core still clears it at once (owner, 2026-12-02, question 10); keeping
  or wiping it at the owner's choice (F-ONB-8) is item 28's, tracked as TR-029.
- **A crash-loop guard** (TRD §14: a counter and a fatal screen after two crashes within 60 seconds) comes with that
  fatal screen (item 29).
- **The design system and theme** (item 4). The notifications use Android's standard look and the `bolt` icon.
- **The battery soak** (NFR-5, TRD §7.2 [VERIFY@M4]: checked at milestone M4, item 30) and an `AlarmManager`
  heartbeat, which the TRD adds only if the soak shows the need.

## Rules and edge cases

- **Airplane mode, or Wi-Fi and data off:** "Waiting for network". When a usable network comes back: one
  `Reconnect`, then "Connecting…", then "Connected" (or "Not linked").
- **A network that flaps** (lost and back several times in a few seconds): each time a usable network appears
  after none, one `Reconnect`; a return to the same network after a loss counts as appearing again.
- **A switch between networks while connected** (Wi-Fi to data): one `Reconnect`, since the old socket belongs to
  the old network. The title reads "Connecting…" until `Connected` (AC-12: within 30 seconds).
- **The network comes back while the watchdog waits or has counted failures:** the network-change `Reconnect` is
  sent, and the watchdog's time and count restart from zero.
- **The core could not start, or a link `Failed`** (any of its causes): "Can't connect. Tap to open"; the service
  keeps running if linked; no network-change or watchdog `Reconnect`; no failure notification. Tapping opens the
  screen, which shows the reason; recovering (a new key, an update, waiting out a ban) is outside this item.
- **Logged out:** "Logged out" for the instant the core reports it, then "Connecting…" and "Not linked" as the core
  starts linking again. ZapFast now counts as not linked, so the service stops 60 seconds after the screen is not
  open (it usually is not), which ends the new pairing sessions.
- **The owner leaves the screen while linking:** if the account is not linked 60 seconds later, the service stops
  and the code shown dies; opening ZapFast again starts a new session.
- **Two starts at once** (the screen opens while the service is starting at boot): one service, one core; the
  second start starts no second core and still puts the service in the foreground.
- **The owner swipes ZapFast away in Recents:** linked, the service and the connection keep running; not linked,
  the service stops 60 seconds later.
- **The owner force-stops ZapFast** (App info › Force stop, or "Stop" in Android's list of active apps): Android
  stops everything and does not let it start again until the owner opens it or restarts the phone. This is Android's
  behaviour; ZapFast does not work around it.
- **The owner dismisses the connection notification** (Android 14 and later allow it): the service keeps running;
  the notification comes back at the next change of title.
- **The notification permission is not granted:** the service and the watchdog run; neither notification is seen.
  Android's list of active apps still shows ZapFast.
- **Existing data:** the archive and the key from change 004 are used as they are; nothing is migrated. Linking
  fills the archive with the owner's history (question 2).

## Alternatives considered

- **Always on, even unlinked** (the owner's first answer, 2026-12-01): the core would start a new pairing session
  every few minutes, all day, and the stop path would have no caller. The owner chose "only while open" once that was
  known (2026-12-02, question 1).
- **A periodic job instead of a service** (WorkManager): rejected by PRD D-12; it delays messages and calls by
  minutes.
- **Reconnect on every network event, including changes on the same network:** each drops a working socket;
  whatsapp-rust and the core's own checks already handle drops on the same network.
- **No watchdog of our own:** neither the core nor whatsapp-rust knows whether Android has a usable network, so a
  backoff can leave the link down after the network is fine (TRD §7.2 asks for one).
- **A watchdog that keeps forcing every 2 minutes, or with a growing interval:** up to 720 forced connections a day
  on a network that cannot reach WhatsApp (R-1); a growing interval adds a curve to test for little gain. Three
  forced tries, then the owner is told and the core keeps its own retries.
- **Reconnect in `Failed`:** during a temporary ban or with an outdated client it would connect again into the
  refusal (R-1); telling the causes apart means matching the core's wording. Rejected (owner, 2026-12-02,
  question 7).
- **`Relink` instead of `Reconnect` while not linked:** would replace the pairing session the owner may be using;
  item 6 owns the link states (question 6).
- **Stop the service when the core cannot start:** the owner would get no sign outside the app.
- **Keep the core's sleep check and measure first:** a linked phone would reconnect after most sleeps meanwhile.
  The owner chose the fork change (2026-12-02, question 9).
- **Show the failure only in the connection notification:** quieter but easy to miss; the owner chose a separate
  notification (question 5).
- **Ask for the permissions now on the link screen:** throwaway code that item 6 replaces (question 3).

## Risks and limits

- **The real account (PRD R-1).** Linking adds a device to the owner's account and brings their history onto the
  OnePlus. Reconnects come from four places: whatsapp-rust's own retries, the core's silence and lost-socket checks,
  this item's network rule (one per network change) and its watchdog (at most three in a row, then none until
  `Connected` or a network change). None reconnects in `Failed` or `LoggedOut`. Nothing caps the total; the logs show
  every reconnect ZapFast asks for.
- **A logout wipes the archive unattended.** If the primary phone removes the device, or after about 14 days without
  it (R-9), the core clears the archive with nobody asked; PRD F-ONB-8 wants the owner's choice. Accepted for this
  item's run (owner, 2026-12-02, question 10): the history stays on the primary phone and re-syncs on a new link.
  TR-029 tracks it for item 28.
- **The way back is not walked.** After this item the OnePlus stays linked and always connected with a debug build.
  Unlinking is not done here; uninstalling the app would not remove it from the primary phone's linked devices (the
  owner removes it there).
- **Battery.** An always-on connection costs battery; not measured here (NFR-5, item 30's soak). The battery use
  Android shows after the run is recorded in build.md.
- **The ROM stops the service** (PRD R-3). Without the battery exemption (item 6), crDroid may still restrict it;
  the run checks a restart after Android ends the process, not days of idling.
- **Android may refuse a restart in the foreground** from the background without the battery exemption. ZapFast
  logs it and stops cleanly; it then stays off until the screen opens. AC-16 checks the real configuration.
- **A crash loop:** a core that panics at start ends the process; Android restarts the service after a growing delay,
  and each restart is a new connection. No guard until item 29.
- **A validated network that cannot reach WhatsApp** (a firewall): three forced reconnects, then the failure
  notification; the core keeps its own retries.
- **A network Android cannot validate but that works** (Android's check blocked): "Waiting for network" and no
  watchdog, though the core's own retries may still connect it.
- **Stopping the core** is new code on the path that keeps the archive consistent; a stop that misses its deadline
  ends the process.
- **Security:** the service and the boot receiver are not exported; the notifications' tap actions are explicit and
  immutable (TRD §12.3); the lock screen shows only the titles above, never account data.
- **The device name** the primary phone shows for the link is the core's own (`ZapFast (<host name>)`); not this
  item's.

## Acceptance criteria

| ID | When | Then | Checked by |
|---|---|---|---|
| AC-1 | The app is opened after a fresh install | The service starts, the core starts once, the title reads "Not linked" (usable network) | Hands-on, emulator with network, unlinked |
| AC-2 | On the OnePlus, the first open after installing this build over change 004's, before linking | The same as AC-1, with the archive and key from change 004 | Hands-on, OnePlus; logcat |
| AC-3 | The process starts without the screen (boot, update, restart by Android) | The core starts only through the service, never because the process started | Unit test; logcat |
| AC-4 | Each row of the title table, and the combined cases (no usable network with `Failed`, `LoggedOut`, `Connected`, `Unlinked`) | The table's title, silent, on channel `connection`, with the `bolt` icon | Unit test (state → title); instrumented test with the fake core (posted title, channel) |
| AC-5 | The notification is tapped | ZapFast's screen opens | Hands-on, OnePlus |
| AC-6 | The emulator is in airplane mode | "Waiting for network"; no `Reconnect` | Instrumented test, `assertOffline` first |
| AC-7 | The network rule: the network present at start; a usable network after none; a switch; a flap; a change on the same network; each link status | One `Reconnect` exactly where the rule says, none elsewhere; none in `Starting`, `Failed`, `LoggedOut` | Unit test (fake network, fake core) |
| AC-8 | The link is down with a usable network | Forced `Reconnect` at 2, 4 and 6 minutes awake; the failure notification 2 minutes after the third if not `Connected`; then nothing; reset on `Connected` or a network change; paused by the other statuses and by losing the network | Unit test (fake clock) |
| AC-9 | The failure notification after three failures | Posted once on channel `errors` with the spec's words, alerting once; gone on `Connected`; not posted again until a reset and three new failures; tapping opens the screen | Unit test (fake clock); instrumented test with the fake core (posted, channel); hands-on (tap) |
| AC-10 | Not linked, the screen leaves the foreground | The service stops after 60 seconds and the core stops; back within 60 seconds, nothing stops; reopened while the core stops, the core starts again after the stop | Unit test (fake core, fake clock); hands-on, emulator |
| AC-11 | The core is stopped | Off the main thread; the events sent while stopping are delivered in order; `CoreState` ends `Stopped`; a missed deadline leaves `CoreState` `Failed` and the process ends after the service stops | Unit tests (fake core); instrumented test, emulator offline, `assertOffline` first |
| AC-12 | The owner links the OnePlus with a pairing code they enter on the primary phone; the code is requested from a session started fresh just before, with no network change while it is pending | "Not linked" → "Connecting…" → "Connected"; the preference reads linked | Hands-on, OnePlus, the owner's account |
| AC-13 | Linked, the app is swiped away and the phone is left with the screen off for 30 minutes | "Connected" throughout; the service never stopped; no "resumed after … asleep" reconnect in logcat | Hands-on, OnePlus; logcat |
| AC-14 | Linked, Wi-Fi off with mobile data on, then on again | One `Reconnect` from ZapFast at each switch; "Connected" within 30 seconds of each | Hands-on, OnePlus |
| AC-15 | Linked, airplane mode on, then off | "Waiting for network", then one `Reconnect` and "Connected" within 30 seconds | Hands-on, OnePlus |
| AC-16 | Linked, without the battery exemption, Android ends the process with the screen locked and off (method in the plan) | The service and core come back without unlocking, one core start per process, "Connected", no "could not resolve" loop; a refused foreground start, if any, is logged and ends cleanly | Hands-on, OnePlus; logcat |
| AC-17 | Linked, the phone restarts and is unlocked once | Nothing starts before the unlock; after it the service starts without opening the app and reads "Connected" within 60 seconds | Hands-on, OnePlus |
| AC-18 | Linked, the debug build is installed over itself | The service starts again without opening the app; "Connected" | Hands-on, OnePlus |
| AC-19 | Any run above, after the owner sends a marker text in a chat they name for the run | logcat has no message contents (the marker), phone number, JID, key, pairing code, QR payload, network name or IP address from the app | Hands-on: search by the marker and by pattern, as change 004 AC-9 |
| AC-20 | The bridge's command list, and the fork's link check | `Reconnect` exposed and mapped, no other new command; on Android the clock-gap check is off and the silence and lost-socket checks stay | Rust tests in `zapfast-ffi` and in the fork |
| AC-21 | The link screen after a code arrives | The "Test only" line is gone; the rest is unchanged | Unit test; hands-on |
| AC-22 | All checks in CLAUDE.md, "Commands", including the service's instrumented tests | Pass; CI runs the service's instrumented tests; none reaches WhatsApp | Commands; CI |

## Concerns

- **TRD §6.3** changes: "Until the service exists (item 5), `ZapFastApplication.onCreate` starts the core" goes;
  "User unlinks/wipes → CoreBridge.shutdown(); service stops itself if not linked" becomes "the service stops 60
  seconds after the screen leaves while not linked"; the rule "the service runs only while onboarding is visible"
  stays, read as "while ZapFast's screen is open" until onboarding exists. Amended in this change.
- **TRD §7.2** changes: the notification shows the state as its title, not text; a switch between networks also
  reconnects (§7.2 says only "after loss"); the watchdog stops forcing after three failures; the failure
  notification's words and lifecycle; what a usable network is. Amended in this change.
- **Platform review Problems #4** is fixed here; its row and TRD §5.5 are updated with the change.
- **The core fork** changes (question 9): a pull request into `android-core` in `Mrunal-Shah7/zapfast`, which the
  owner approves and merges (system map, "What only the owner can run"), then a submodule move here.
- **Linking the owner's account** (AC-12 to AC-19) changes the real account; the owner allowed it for this item's
  run (2026-12-01, question 2). The owner enters the code; nothing is sent by ZapFast, unlinked or wiped. The marker
  text in AC-19 is sent by the owner, in a chat they name for that run (CLAUDE.md, Safety).
- **Shared devices:** restarts and network switches on the emulator and the OnePlus are checked with the item-4
  session first (owner, 2026-12-01, question 4).
- **PRD F-NOT-1** says the notification "shows the connection state": the titles above are how. No PRD change.
- **CI and commands:** the emulator job's path filter and command grow to cover the service; CLAUDE.md "Commands"
  names the new command.

## Questions for the owner

1. Before linking, should the service run?
   **Answer (owner, 2026-12-01):** always on, even unlinked. **Revised (owner, 2026-12-02)** after the review showed
   the core starts a new pairing session every few minutes while unlinked: only while ZapFast's screen is open.
2. Link the OnePlus for real in the hands-on run?
   **Answer (owner, 2026-12-01):** yes, during item 5.
3. The two permissions before onboarding?
   **Answer (owner, 2026-12-01):** left to item 6; granted by hand for checks.
4. Restart the phones and switch their network?
   **Answer (owner, 2026-12-01):** yes, both, after checking the item-4 session is not using the device.
5. The failure notification?
   **Answer (owner, 2026-12-01):** on an "Errors" channel, "ZapFast can't reach WhatsApp" / "Messages may be
   delayed. Tap to open.", cleared by itself when connected.
6. TR-026?
   **Answer (owner, 2026-12-01):** stays item 6's; item 5 reconnects on network changes whatever the link state
   (narrowed by question 7).
7. Reconnect on a network change or by the watchdog while `Failed` or `LoggedOut` (`Failed` includes a temporary
   ban and an outdated client)?
   **Answer (owner, 2026-12-02):** never in either.
8. Remove the link screen's "Test only" line?
   **Answer (owner, 2026-12-02):** remove it now.
9. On Android the core reconnects after nearly every sleep of 30 seconds or more. Fix it in the fork now, or measure
   first?
   **Answer (owner, 2026-12-02):** fix it in the fork now.
10. A logout wipes the archive unattended (F-ONB-8 wants the owner's choice). Link anyway?
    **Answer (owner, 2026-12-02):** yes: accept, record (TR-029), fix in item 28.

## Revisions

- 2026-12-03 (owner): the OnePlus checks, AC-2, AC-5 and AC-12 to AC-19 (the first open over change 004's build, the tap, linking the
  owner's account and everything checked while linked, including the 30 minutes with the screen off that shows the
  fork's `link_watch` change on a phone), move to build-order item 6, which links the phone anyway. Item 5 merges on
  its automated tests and the emulator run (AC-1, AC-10).
- 2026-12-06 (owner, change 007 spec question 2): the service and the core no longer start on the first open: they
  wait for onboarding's risk acknowledgment ("Get started"). AC-1 and AC-2's first-open expectation are replaced by
  [spec 007](../007-onboarding/spec.md) AC-1 and AC-22; AC-16 is run without the battery exemption, before it is
  granted (spec 007 AC-24).
