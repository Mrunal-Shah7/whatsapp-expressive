# 08. Notifications and system integration

_2026-11-29. Made from the product documents; the connection service added by change 006 (TR-028, 2026-12-02). The
rest (message notifications, share target, deep links, shortcuts) is still a plan. Marks: see [README.md](README.md)._

## Planned changes

| Change | Kind | What will change | Triage | State |
|---|---|---|---|---|
| [046-hardening](../changes/046-hardening/plan.md) (build order #30) | full | Item 30 measures here: the crash handler passes crashes on to Android; connected battery and notification-delay runs (NFR-5, NFR-6) | TR-074 | plan |
| Build order #5 | full | Connection foreground service, boot and update start, network monitor, watchdog (F-NOT-1/2) | TR-028 | merged (PR 12) |
| Build order #6 | full | Onboarding asks for `POST_NOTIFICATIONS` and the battery exemption; the service waits for the risk acknowledgment before its first start; the connection words shared with the screens ([change 007](../changes/007-onboarding/spec.md)) | TR-030 | building |
| Build order #15 | full | Share target, deep links, launcher shortcuts (F-SYS-2–4) ([change 030](../changes/030-share-and-links/spec.md)) | TR-057 | spec accepted; plan part 1 agreed (PR 60) |
| Build order #16 | full | Message notifications: MessagingStyle, reply, mark read, withdrawal, channels, badge, which app announces (F-NOT-3–11) ([change 031](../changes/031-message-notifications/spec.md)) | TR-058 | intent and spec accepted (PRs 63, 67); plan part 1 agreed |
| [047-group-calls-and-tile](../changes/047-group-calls-and-tile/spec.md) (build order #31) | full | Quick Settings tile (F-SYS-6, P2); group call notifications and call links from other apps | TR-075 | spec accepted (owner, 2026-12-24, PR 119); plan agreed (owner, 2026-12-24, PR 128) |

The order and what each item covers: [docs/README.md, "Build order"](../README.md#build-order).

## What it is for

Everything that makes the app work while closed and fit into Android: the always-on connection service, restart on boot and update, MessagingStyle notifications with inline reply and read sync, notification channels, conversation shortcuts, the share target, deep links (`wa.me`, invite links) and launcher shortcuts ([PRD §9.14](../../PRD.md#914-notifications-and-background-not), [§9.18](../../PRD.md#918-android-system-integration-sys)).

## Who uses it, and where

- **People:** the owner, the only user ([PRD §4.1](../../PRD.md#41-user)).
- **Screens:** SystemNotifs, ShareTarget, Notifications (settings) (reference PNGs: `docs/design/screens/<Name>-{dark,light}.png`; specs: [DESIGN.md §11](../design/DESIGN.md)).
- **Where it sits:** [PRD §8](../../PRD.md#8-information-architecture-and-navigation) navigation rules.

## How it works

- **The connection service** (`android/service`, change 006): `ConnectionService`, a `remoteMessaging` foreground
  service, owns the core: it starts it when it starts and stops it before it stops (TRD T-04, §6.3). Its logic is
  `ConnectionController`, free of Android. [code; tested: ConnectionControllerTest]
- **When it runs:** linked (remembered in `filesDir/datastore/connection.pb`, set on `Connected`, cleared on
  `Unlinked` or `LoggedOut`), always; not linked, only while ZapFast is on screen, stopping 60 s after the screen
  leaves (awake time). `MainActivity.onStart` starts it; `BootReceiver` starts it after a restart (once unlocked) and
  after an update, only when linked; Android restarts it after a kill (`START_STICKY`). Each start logs its reason
  (screen, boot, update, restart). [code; observed: emulator, change 006 AC-1 and AC-10]
- **The connection notification** (channel `connection`, lowest importance, shown at low by Android, silent, no badge,
  public on the lock screen): its title is the state, first match wins: "Can't connect. Tap to open", "Logged out",
  "Connected", "Waiting for network", "Not linked", "Connecting…". Small icon `ic_stat_bolt` (Material Symbols).
  The words live in `core:data` (`ConnectionStatus`, change 007), shared with the screens. [tested: ConnectionStatusTest,
  ConnectionNotificationsTest]
- **Reconnects:** `AndroidNetworkMonitor` (in `core:data` since change 007, shared with Link) follows the default network (usable = internet, validated, not blocked),
  starting from the one present now. The network at start asks for nothing; a usable network after none, or a
  different usable network, sends one `Reconnect`, only while the link is `Connecting`, `Connected`, `Disconnected`
  or `Unlinked`. [tested: NetworkReconnectsTest, NetworkMonitorTest; observed: one "reconnect: network changed" when
  the emulator's default moved from data to Wi-Fi]
- **Watchdog:** down (`Connecting`/`Disconnected` with a usable network) for 2, 4 and 6 minutes → a forced
  `Reconnect` each; not `Connected` 2 minutes after the third → the failure notification on channel `errors` ("ZapFast
  can't reach WhatsApp" / "Messages may be delayed. Tap to open.") and no more forcing until `Connected` or a
  network change; it clears on `Connected`. [tested: WatchdogTest]
- **Notifications are posted** only with `POST_NOTIFICATIONS` granted (API 33+) or notifications enabled (API 31–32);
  the service runs either way. Onboarding asks for the permission and the battery exemption (change 007), and the
  service does not start before the risk acknowledgment unless already linked. [code; tested: StartPolicyTest]
- **Logs** (tag `zapfast`): "service: started (<reason>)", "network: usable"/"not usable", "reconnect: <why>",
  "watchdog: failure notification shown/cleared", "service: … stopping", "service: stopped". [code; observed]

## Rules it enforces

- The Application never starts the core; only the connection service does, one core per process. [code]
- No `Reconnect` from ZapFast in `Starting`, `Failed` (including a temporary ban and an outdated client) or
  `LoggedOut`, and none for the network present at start. [tested: NetworkReconnectsTest, ConnectionControllerTest]
- At most three forced reconnects in a row from the watchdog. [tested: WatchdogTest]
- The stop never runs on the main thread; a stop that misses its 10 s deadline ends the process. [code; tested:
  RealCoreBridgeTest, StopTest]
- The service and the boot receiver are not exported; the notifications' tap actions are explicit and immutable.
  Nothing starts before the first unlock (the receiver is not direct-boot aware). [code]

## Problems found

| # | Problem | Status |
|---|---|---|
| 2 | "Logged out" practically never shows: the core reports `LoggedOut` and then `Connecting` in one pass of the bridge's dispatcher, and `CoreBridge.state` keeps only the latest; the linked flag clears on the `Unlinked` that follows | Open; item 28 (F-ONB-8), with TR-029 (change 007 left it: Link shows the next `Unlinked` either way) |
| 1 | A crashed instrumentation run left `connectedDebugAndroidTest` successful (exit 0): the service's test APK crashed on `MY_PACKAGE_REPLACED` through the Hilt `BootReceiver` | Fixed in change 006: the test APK's manifest drops the receiver and service; CI fails on any `<failure` in the result files |

## Questions

None open. Answered by the owner on 2026-11-29:

- ZapFast runs on a second phone that also has the official app as a companion; onboarding asks which app owns notifications and calls (F-NOT-11, TR-012). [confirmed]

## How to test it

Unit tests (`.\gradlew test`) and the service's instrumented tests (`:service:connectedDebugAndroidTest` on the
emulator in airplane mode), as in `CLAUDE.md`, "Commands". Hands-on: change 006's build note. Checklist: none yet.

## Not yet checked

- See change 006's [build.md](../changes/006-connection-service/build.md), "Not checked".
- Message notifications, the share target, deep links and shortcuts: not built.
