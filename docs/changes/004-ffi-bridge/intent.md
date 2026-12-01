# Intent: the app starts the core and shows its link status

**Status:** Accepted (owner, 2026-11-30)
**Triage:** [TR-025](../../triage.md) · **Raised by:** owner · **Written:** 2026-11-30 by Claude, with the owner
**From:** [PRD §13 M0](../../../PRD.md#13-milestones-and-release-plan) ("APK installs; core starts; `LinkStatus`
events arrive in Kotlin"), [PRD F-SEC-8](../../../PRD.md), TRD §5 (the bridge), §6.3 (core lifecycle), §10 (the
real-core smoke test), §11.1, §12.2 (Keystore-backed secret store), §15 "M0 spike definition of done"
**Build order:** 3

<!-- Status becomes: Accepted (owner, YYYY-MM-DD) | Rejected (owner, date): reason | Superseded by change NNN.
     Why and for whom. No solution design, no file names. -->

## Problem

Since change 003 the ZapFast core builds for Android, but nothing connects it to the app. The bridge between them
is a placeholder that reports its own version and does not use the core; the Android side has no code for it at
all; and the app never loads the native library. On Android the core also has no way to keep the archive key: the
core-only build has no keyring of its own and refuses to open an archive until the app supplies one (change 003).

So the app cannot start the core, cannot hear anything from it, and cannot ask it for anything. Every item after
this one (the connection service, onboarding and linking, the chat list) stands on that connection. PRD §13's M0
exit asks for exactly this: "APK installs; core starts; `LinkStatus` events arrive in Kotlin."

## Proposed outcome

- The app starts the real core on the phone and on the emulator, with its own folders and with the archive key
  kept by Android's hardware-backed Keystore (TRD §12.2), and shuts it down cleanly.
- Everything the core reports reaches the app in order, and nothing is dropped (TRD §5.5).
- A plain screen shows the core's link status ("not linked" on a fresh install).
- On that screen the owner can type a phone number and request a pairing code, and the code is shown. Nothing is
  linked: the code is not entered on the phone during this item (owner, 2026-11-30). Linking is item 6.
- The bridge's generated code comes out of the build, never out of the repository (TRD §5.6).
- CI proves it without touching WhatsApp: a test on the emulator loads the real library, starts the core with a
  test secret store and no network, receives a link status and shuts down (TRD §10). The core's own tests run in
  this repository's CI, and the stopgap core check from change 003 folds into it (TRD §11.1).
- The TRD's `[VERIFY@M0]` checks that change 003 handed to this item are answered with evidence: whether anything
  in the core needs Android's runtime handle or app context (TRD §4.4), and whether TLS uses the bundled
  certificate roots (TRD §4.4). PRD F-ACT-3 and F-CON-1 ask for two formats to be read from upstream and written
  down.

Someone would notice it by: installing the debug app on the OnePlus and seeing "not linked", then a pairing code
after typing a number; and by CI's smoke test passing on the emulator.

## Affected users and systems

- **Users:** the owner, as developer; the app gains its first screen beyond the scaffold's name.
- **Modules:** [10 Platform](../../system-review/10-platform.md).
- **Outside systems:** WhatsApp's servers, from hands-on runs only, as an unlinked companion (nothing is linked or
  sent); never from CI (TRD §10). GitHub Actions, which gains an emulator run. The core fork, only if the core
  needs a change (by pull request inside the fork, as in change 003).

## Constraints

- **The archive key** is only ever held by the Keystore-backed store: never written in plain form, never logged,
  never replaced by a default store (TRD §12.2; the rule from change 003).
- **Logs** never contain phone numbers, pairing codes, QR or pairing payloads, JIDs or keys (PRD F-SEC-8).
- **The real account:** hands-on runs on the OnePlus and the emulator only (owner, 2026-11-30). The app connects as
  an unlinked companion; the pairing code is displayed but never entered on the phone during this item.
- **Screenshots:** only with a made-up number, or none; real numbers and codes never go into the repository or a
  pull request (owner, 2026-11-30; CLAUDE.md, Safety).
- **The screen:** plain Material 3; `ZapTheme` is item 4 (owner, 2026-11-30). The core is started by the app
  itself; the connection foreground service is item 5 (build order).
- **Audio devices** stay out of reach of the app until items 14 and 25: the core's audio stack needs Android's
  runtime handle when it touches a device (change 003, spec Risks).
- **Layering:** feature code never talks to the bridge directly; it sees the app's own types, never the generated
  ones (TRD §6.2, CLAUDE.md).
- Rust is built in WSL2 or Linux CI only (PRD D-24, TRD T-17); release APKs are arm64 only (PRD D-15).

## Open questions

1. How much of the command and event mirror (TRD §5.3) this item defines: only what linking needs (pairing,
   shutdown, link status), or more now.
2. What the core does when started with no network (CI) and whether "not linked" arrives as an event there.
3. Whether anything in the core needs Android's runtime handle or app context besides the audio stack (TRD §4.4),
   and whether TLS works on the device without the system certificate store.
4. How the emulator run fits CI: on every pull request or only when the bridge changes, and what it costs.
5. What happens on screen when the Keystore key is lost or the core fails to start (TRD §12.2 names an "Archive
   key lost" screen; that may belong to item 6).

## Revisions

None.
