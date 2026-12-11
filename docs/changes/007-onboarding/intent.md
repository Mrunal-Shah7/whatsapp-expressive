# Intent: first run, linking and the initial sync

**Status:** Accepted (owner, 2026-12-06)
**Triage:** [TR-030](../../triage.md) · **Raised by:** Owner · **Written:** 2026-12-06 by Claude, with the owner
**From:** [PRD §9.1](../../../PRD.md#91-onboarding-and-linking-onb) F-ONB-1 to F-ONB-7; [PRD §11.1](../../../PRD.md#111-onboarding); [PRD §4.2](../../../PRD.md#42-device-topology-per-d-07) and D-07; DESIGN §10 and §11 "Onboarding & lock" (Welcome, Permissions, LinkCode, LinkQR, Syncing); item 5's OnePlus checks, [spec 006](../006-connection-service/spec.md) AC-2, AC-5, AC-12 to AC-19 (moved here by the owner, 2026-12-03); [TR-026](../../triage.md)
**Build order:** 6

## Problem

ZapFast cannot yet be linked to the owner's account in a way the PRD accepts. Today the app opens straight onto a
plain Material 3 test screen from change 004: a status line ("Not linked"), a phone-number field and a "Request
pairing code" button. Nothing else of onboarding exists:

- No risk acknowledgment. The PRD wants one before anything else (F-ONB-1: "Continuing requires an explicit
  acknowledgment, which is stored").
- No permission step. The connection service from item 5 posts its notification only if `POST_NOTIFICATIONS` was
  granted, and nothing asks for it (F-ONB-2). Nothing asks for the battery-optimisation exemption either (F-ONB-3),
  which the always-on connection needs on the owner's ROM ("without it messages may be delayed").
- Only one link path, and a bare one. No country picker, no copy button, no steps (F-ONB-4). No QR at all: the core
  makes and rotates one, but it stays inside the core (F-ONB-5). D-07 makes QR the owner's alternative path, since
  ZapFast runs on a second phone the primary can scan.
- The link status is a line of text. The PRD wants "Starting, Waiting, Connecting, Connected, Failed with reason"
  with a loading indicator that morphs to a success shape (F-ONB-6).
- After linking, nothing shows that the history is syncing or lets the owner move on while it does (F-ONB-7).
- The screen can lie about the connection. In change 004's run the connection had died while the phone slept, the
  screen still said "Not linked", and "Request pairing code" failed 21 ms later with "Could not link by phone
  number" (TR-026). The core reports a dead pre-link connection as plain "unlinked", so the screen cannot tell the
  owner to wait, or why the request failed.
- Item 5's checks on the OnePlus were never run, because they need the owner's account linked: the first open over
  change 004's build (AC-2), tapping the connection notification (AC-5), and linking, staying connected through
  sleep, network switches, process death, a restart and an update, with nothing private in logcat (AC-12 to AC-19).
  The owner moved them here on 2026-12-03.

The design for each screen already exists (`docs/design/screens/Welcome`, `Permissions`, `LinkCode`, `LinkQR`,
`Syncing`, dark and light), and item 4's design system has the theme, shapes, type and loading indicators they use.

## Proposed outcome

On a fresh install the owner goes from opening ZapFast to a linked, syncing account through the PRD's onboarding,
drawn as the design shows. The PRD's words:

> F-ONB-1: The welcome screen explains in two lines that ZapFast is an unofficial companion client and that the
> account is at risk. Continuing requires an explicit acknowledgment, which is stored.
>
> F-ONB-2: Request the `POST_NOTIFICATIONS` permission with a rationale screen.
>
> F-ONB-3: Request a battery-optimization exemption with a rationale; explain that without it messages may be
> delayed. If denied, show a persistent warning chip in Settings.
>
> F-ONB-4: **Pairing-code link** (default tab): the user enters their phone number with a country picker (default
> +91). The app shows the 8-character code in large expressive type with a copy button, plus step-by-step
> instructions (WhatsApp → Linked devices → Link a device → Link with phone number instead).
>
> F-ONB-5: **QR link** (second tab): show the QR full-width, refresh it automatically as the core rotates it, and
> hold screen brightness while it's visible.
>
> F-ONB-6: Show live link status (Starting, Waiting, Connecting, Connected, Failed with reason) with an M3E
> LoadingIndicator, and morph to a success shape on Connected.
>
> F-ONB-7: After linking, show the initial sync progress (count or percent) and let the user enter the app while
> the sync continues in the background.

How the owner would notice:

- The first open shows Welcome; "Get started" works only after ticking "I understand the risk", and the tick is not
  asked again.
- Permissions asks for notifications and the battery exemption, each with its reason; either can be refused and
  onboarding goes on.
- Link offers a pairing code (default) and a QR. A code appears in large type with a copy button and the steps; the
  QR fills the width, renews itself while shown and keeps the screen bright.
- The status under either tab says truthfully what is happening, including "the connection is down, retrying"
  instead of "Not linked", and a failed request says why.
- Once the primary phone accepts, the indicator becomes a success shape, then "You're linked" shows the sync's
  progress and a way into the app.
- Opening ZapFast later, once linked, does not show onboarding again.
- Item 5's connection behaviour is proven on the OnePlus with the owner's own account.

## Affected users and systems

- **Users:** the owner, on Phone 2 (the OnePlus), the first time ZapFast runs and whenever it is not linked
  (PRD §4.1, §4.2).
- **Modules:** 01 Onboarding and linking (all five screens, the link states, the stored acknowledgment); 08
  Notifications and system (the notification permission and battery exemption the service relies on, and item 5's
  OnePlus checks); 10 Platform (what the bridge passes from the core: the QR, sync progress, a truthful pre-link
  state; possibly a change in the core fork).
- **Outside systems:** WhatsApp's servers (linking the real account); the primary phone's WhatsApp app, where the
  owner enters the code or scans the QR.

## Constraints

- **The owner links, in person.** The owner types their own number and enters the code or scans the QR on the
  primary phone. No number, code, QR payload or JID is written to a file, log, doc, test fixture or screenshot
  (CLAUDE.md, Safety; PRD F-SEC-8). Screenshots use the design mocks' fake data.
- Unlinking, relinking, wiping the archive or deleting the Keystore key (uninstalling the debug app does that) need
  the owner's go-ahead in that session.
- Screens follow `docs/design/` and are built on item 4's `ZapTheme` and `core:designsystem` (experimental M3E APIs
  only through its wrappers); each gets Roborazzi images in dark and light that match the PNGs (DESIGN §13).
- Feature modules never depend on `core:bridge`, and screens see `core:model` types only (TRD §6.2).
- Item 5's service owns the core's start and stop; onboarding must not start the core another way.
- What happens when the account is logged out remotely (F-ONB-8: "Device unlinked", keep or wipe) is item 28's, and
  so is the unattended archive wipe (TR-029). This change does not touch them.
- Instrumented tests run only on the emulator, offline; CI never reaches WhatsApp (TRD §10).

## Open questions

1. **What "Open chats" leads to.** The chat list is item 7. Until it exists, where does the Syncing screen's button
   go: an empty placeholder screen, or does the button wait for item 7?
   **Answer:** Claude decides until item 7 is built (owner, 2026-12-06). Assumption, to be settled in the spec: the button opens a minimal placeholder home that shows the connection state, replaced by the chat list in item 7.
2. **The battery warning chip** (F-ONB-3: "If denied, show a persistent warning chip in Settings"). Settings is item
   28. Is the chip left to item 28, or does this item show the warning somewhere else until then?
   **Answer:** Wait for item 28 (owner, 2026-12-06).
3. **Sync counts.** The Syncing mock shows "46 chats · 1,284 messages so far" and a percentage. The core reports a
   percentage only. Is percent alone enough for now (F-ONB-7 says "count or percent")?
   **Answer:** Percent alone is enough (owner, 2026-12-06).
4. **The phone number on Syncing.** The mock shows the linked number and the device name ("ZapFast (Android)"). Show
   the owner's own number there (on screen only, never logged), or leave it out?
   **Answer:** Show the owner's number, on screen only (owner, 2026-12-06).
5. **Country picker.** F-ONB-4 defaults to +91. A full country list, or a short list with +91 first and free entry
   of the code?
   **Answer:** A short list with +91 first (owner, 2026-12-06).
6. **Re-entering onboarding.** If the app is not linked but the risk was already acknowledged (for example after an
   unlink by item 28, or a failed link), does it open on Permissions, on Link, or on Welcome again?
   **Answer:** It opens on Link (owner, 2026-12-06).
7. **The test link screen.** Change 004's plain link screen goes away once Link replaces it. Is anything on it worth
   keeping (for example as a debug-only screen)?
   **Answer:** Nothing is kept (owner, 2026-12-06).
8. **Core fork.** Showing the QR, sync progress and a truthful "connection down" state before linking may need a
   change to the core fork (by pull request inside the fork, as item 5 did). Is that acceptable for this item?
   **Answer:** Yes (owner, 2026-12-06).
9. **Hands-on run.** Item 5's OnePlus checks need the owner's account linked and the owner present for about an
   hour (including 30 minutes asleep, a restart and an update). Is one session for all of them, after the screens
   are built, the right plan?
   **Answer:** Yes, one session after the screens are built (owner, 2026-12-06).

## Revisions

None.
