# Intent: the connection stays alive in the background

**Status:** Accepted (owner, 2026-12-01)
**Triage:** [TR-028](../../triage.md) · **Raised by:** Owner · **Written:** 2026-12-01 by Claude, with the owner
**From:** [PRD §9.14](../../../PRD.md#914-notifications-and-background-not) F-NOT-1, F-NOT-2; [PRD §6](../../../PRD.md#6-locked-decisions-decision-log) D-12; [PRD §15](../../../PRD.md#15-risks-and-mitigations) R-3; [PRD §3](../../../PRD.md#3-goals-and-non-goals) G-3; TRD §6.3, §7.1, §7.2, §4.4, T-04, T-14; DESIGN §11 SystemNotifs
**Build order:** 5

## Problem

ZapFast is a companion device: WhatsApp sends it no push messages, so it hears about a message or a call only while
its own connection is open. The PRD makes that connection always on (D-12: "**Always-on foreground service**",
because "Companions get no push"), and every later item that must work with the app closed depends on it: message
notifications (item 16), incoming calls (item 25), and the 2-second delivery target (G-3, NFR-6).

Today nothing keeps the connection alive. The core starts with the app's process and lives only as long as Android
lets that process live:

- When the owner leaves the app, Android may stop the process at any time, and the connection goes with it; nothing
  starts it again until the owner opens the app.
- After the phone restarts or the app is updated, nothing connects until the owner opens the app.
- A process started behind the lock screen got no network at all: the core's first connection attempt failed and
  kept retrying until the phone was unlocked (change 004, hands-on AC-6; TRD §4.4).
- When the network changes (Wi-Fi to mobile data, or back from no signal), nothing tells the core to try again at
  once; it waits for its own retry.
- When the connection is silently dead, nothing notices. In change 004's hands-on run the connection had gone while
  the phone slept, the screen still said "Not linked", and a pairing request failed at once (TR-026).
- Nothing shows the owner, outside the app, whether ZapFast is connected.

Stopping the core has never been exercised: the app has no caller of it yet, and three edges are known (platform
review, Problems #4: events lost while stopping, a state left "running" after a stop that did not finish, a possible
hang when stopped from the main thread).

## Proposed outcome

Once linked, ZapFast stays connected whenever the phone has a network, without the owner opening it, and the owner can
see the connection's state at a glance. The PRD's words:

> F-NOT-1: An always-on foreground service keeps the connection alive. Its persistent notification is minimal (low
> importance, silent, its own channel) and shows the connection state.
>
> F-NOT-2: The service starts on boot and after an app update, and restarts if killed. A network change triggers an
> immediate reconnect.

How the owner would notice:

- A silent, low-importance "ZapFast" notification sits in the shade while the connection service runs, and says
  whether ZapFast is connected, connecting or waiting for a network. Tapping it opens the app.
- After a phone restart or an app update, ZapFast connects again without being opened.
- After Android or the owner's ROM stops the app, it comes back by itself.
- Switching Wi-Fi off and on, or losing and regaining signal, brings the connection back within seconds.
- A connection that stays down while a network is available is retried by itself and, if it keeps failing, the owner
  is told by a notification rather than finding out from missing messages.
- Starting and stopping the core is safe: nothing is lost or left in a wrong state when the service stops it.

## Affected users and systems

- **Users:** the owner, on the phone that runs ZapFast as a companion (PRD §4.2), whether or not the app is open.
- **Modules:** 08 Notifications and system (the service, the boot and update start, the connection notification);
  10 Platform (who starts and stops the core, and the stop's known edges); 01 Onboarding and linking only where the
  link status the service reads is shared with item 6.
- **Outside systems:** WhatsApp's servers (every reconnect is a real connection for the owner's account); Android's
  rules for foreground services, starting at boot, and battery and network restrictions; the owner's ROM (crDroid on
  the OnePlus, PRD R-3).

## Constraints

- Android's own limits decide the service's kind and when it may start (TRD T-14: a kind without Android 15's time
  limit, allowed to start at boot). minSdk 31, targetSdk 37.
- No permanent wake lock; the battery target is NFR-5 (3% a day, provisional until M4). The 24-hour soak that proves
  it is not this item's (TRD §7.2 [VERIFY@M4]).
- Asking for the notification permission and the battery-optimisation exemption belongs to onboarding (F-ONB-2,
  F-ONB-3, item 6), with its own screens.
- The link states and the onboarding screen belong to item 6, and so does TR-026 ("Not linked" shown for a dead
  connection).
- One core per process, and the core lives as long as the connection service (TRD T-04).
- No real WhatsApp traffic in CI or automated tests; every test that starts the real core checks first that the
  device is offline (CLAUDE.md, Safety).
- Hands-on runs use the owner's real account. Never unlink, relink, wipe the archive or delete the Keystore key
  without the owner's go-ahead in that session.
- Logs never contain message contents, numbers, JIDs, keys or pairing payloads (F-SEC-8).
- The design system is item 4's (a parallel session); the notification uses no theme of its own.

## Open questions

1. **Before linking.** TRD §6.3: "If the user hasn't linked yet, the service runs only while onboarding is visible.
   After linking, it runs always." Should item 5 already stop the connection when the app leaves the screen while
   nothing is linked (today the core keeps running), or keep it running until item 6 builds onboarding?
2. **Linking in the hands-on run.** Nothing is linked yet (change 004 never entered the code). Without a real link,
   "Connected", the start after a restart while linked, and the reconnect while linked cannot be seen on a phone.
   Does the owner want to link the OnePlus for real during item 5's run, or should item 5 check the unlinked phone
   and the emulator only and leave the linked journey to item 6?
3. **The two permissions before onboarding exists.** Without the notification permission the service runs but its
   notification is hidden; without the battery exemption the ROM may delay or stop it. Should item 5 leave both to
   item 6 and grant them by hand for its checks, or add a temporary ask to the plain link screen?
4. **The phones.** May item 5's run restart the OnePlus and the emulator (to check the start on boot), and toggle
   their Wi-Fi and data? Both are shared with the item-4 session.
5. **The failure notification.** TRD §7.2: "After 3 failures, show an error notification." What should it say, and
   should it go away by itself when the connection comes back? (Wording can be settled in the spec.)
6. **TR-026.** The core reports a dead connection before linking as "Not linked", so a watchdog that looks for a
   "disconnected" state would not see it. Confirm that TR-026 stays item 6's, and item 5 reconnects on network
   changes whatever the link state.

## Revisions

None.
