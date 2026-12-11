# Spec: first run, linking and the initial sync

**Status:** Accepted (owner, 2026-12-06)
**Triage:** [TR-030](../../triage.md) · **Intent:** [intent.md](intent.md) · **Written:** 2026-12-06
**From:** [PRD §9.1](../../../PRD.md#91-onboarding-and-linking-onb) F-ONB-1 to F-ONB-7; [PRD §11.1](../../../PRD.md#111-onboarding); [PRD §4.2](../../../PRD.md#42-device-topology-per-d-07), D-07; F-SEC-8; NFR-5 · [DESIGN.md](../../design/DESIGN.md) §10, §11 "Onboarding & lock", §13 · [spec 006](../006-connection-service/spec.md) AC-2, AC-5, AC-12 to AC-19 · [TR-026](../../triage.md) · [build order](../../README.md#build-order) item 6
**Modules:** [01 Onboarding and linking](../../system-review/01-onboarding-and-linking.md), [08 Notifications and system](../../system-review/08-notifications-and-system.md), [10 Platform](../../system-review/10-platform.md)
**EGM review:** spec 2026-12-06: 1 blocker, 17 major, 4 nit (consolidated from 2, 50, 52); 21 fixed, 1 contested in part, 1 escalated (answered), 5 declined

<!-- Status becomes: Accepted (owner, YYYY-MM-DD) | Superseded by change NNN.
     EGM review becomes the result line written by the egm-gate skill, or: skipped (role, YYYY-MM-DD): reason.
     It must be one of those two before the status is Accepted.
     Behaviour as a user or caller sees it. How to build it belongs in plan.md. -->

## Summary

ZapFast cannot yet be linked the way the PRD asks: the first open shows change 004's bare test screen, nothing asks
for the permissions the connection needs, the QR never reaches the screen, and before linking a dead connection
still reads "Not linked" ([intent](intent.md), TR-026). This change makes the first open the PRD's onboarding, drawn
as `docs/design/screens/` shows: Welcome with the risk acknowledgment, Permissions, Link by pairing code or QR with a
live status, and "You're linked" with the history sync's progress, then a plain Home until the chat list exists.
Once the screens are built, item 5's checks on the owner's phone run with the owner's account.

## Words used here

- **Build-order items named here** ([docs/README.md](../../README.md#build-order)): item 4, the design system
  (change 005); item 5, the connection service (change 006, whose spec is "spec 006"); item 7, the chat list; item
  16, message notifications; item 23, privacy and security; item 28, settings, unlink and relink; item 30, the
  battery soak. **Change 004** is the FFI bridge, which added the test link screen this change removes.
- **The core:** the Rust WhatsApp client the app is built on (`core/zapfast`). **The fork:** the owner's fork of the
  upstream ZapFast project ([`Mrunal-Shah7/zapfast`](https://github.com/Mrunal-Shah7/zapfast), branch
  `android-core`), which is where the core's code lives; core changes go there by pull request inside the fork. It
  also contains the upstream desktop app, which is not built for Android.
- **The bridge:** the layer through which the app starts and commands the core and hears its events
  (`rust/zapfast-ffi` and `core:bridge`).
- **`CoreState`**, the bridge's own run state: `Stopped`, `Starting`, `Running(<link status>)`, `Failed(reason)`.
  **The link status**, what the core reports while running: `Starting`, `Unlinked`, `Connecting`, `Connected`,
  `Disconnected(reason)`, `LoggedOut`, `Failed(reason)`.
- **The archive:** the encrypted store on the phone that holds the account's messages; **the key** is the Android
  Keystore key that unlocks it (change 004).
- **The connection service:** item 5's foreground service, which starts and stops the core. Not linked, it runs only
  while ZapFast's screen is open and stops 60 seconds after the screen leaves; linked, it runs always.
- **Acknowledged:** the owner ticked "I understand the risk" and tapped "Get started" once. Stored on the phone (an
  app preference, no secret) and never asked again on this install.
- **Linked:** item 5's preference: set on `Connected`, cleared on `Unlinked` or `LoggedOut`.
- **The owner:** the only user (PRD §4.1). **The OnePlus:** the owner's second phone, where ZapFast runs as a
  companion (PRD §4.2, Phone 2). The owner's primary phone runs the official WhatsApp app.
- **Spec question N** is under "Questions for the owner" below; **intent question N** is in [intent.md](intent.md).
- Shape names (Cookie9, Clover, SoftBurst, …) and text styles (`displayHero`, `screenTitle`, …) are the design
  system's tokens, defined in DESIGN.md.

## What will change

The screens live in the `feature:onboarding` module (Home too, until item 7). Looks come from the PNGs and DESIGN §11
(DESIGN §1.2); this spec gives the behaviour, the words, and what the mocks do not draw.

### Where the app opens

| Stored state | The app opens on |
|---|---|
| Not acknowledged | Welcome |
| Acknowledged, not linked | Link, pairing-code tab (intent question 6) |
| Linked | Home |

- Linked always wins: a linked install opens Home even if no acknowledgment is stored (an install linked before
  this change). Such an install never sees Welcome.
- Syncing is shown once, right after linking. A later open while the history still syncs opens Home, which shows
  the progress too.
- While Home is open, if the link becomes not linked (the primary phone removed the device), the app moves to Link.
  What happens to the archive then is unchanged ([TR-029](../../triage.md), item 28).
- **Nothing reaches WhatsApp before the acknowledgment** (spec question 2). While not acknowledged, opening the app
  does not start the connection service, so the core does not start. "Get started" starts it; from then on item 5's
  rules apply. This replaces spec 006's AC-1 and AC-2 expectation for the first open, recorded in spec 006's
  Revisions.

### Welcome (`Welcome-{dark,light}.png`, F-ONB-1)

As DESIGN §11 "Welcome" and the PNG. Words: "ZapFast"; "WhatsApp, native and fast."; the risk card "**Unofficial
client** / ZapFast links to your account as a companion device. Using an unofficial client may break WhatsApp's
terms and could get your number suspended." with the checkbox "I understand the risk"; the button "Get started →";
the footnote "Not affiliated with WhatsApp or Meta".

- "Get started" is enabled only while the box is ticked. It stores the acknowledgment, starts the connection
  service and opens Permissions. The tick alone stores nothing.
- Back from Permissions shows Welcome ticked. Unticking then disables the button but does not withdraw the stored
  acknowledgment.
- With reduced motion (item 4's rule) the large cookie does not breathe.

### Permissions (`Permissions-{dark,light}.png`, F-ONB-2, F-ONB-3)

As DESIGN §11 "Permissions" and the PNG. Words: "STEP 1 OF 2"; "Stay connected"; "Linked devices don't get push
from WhatsApp. ZapFast keeps its own connection open so messages and calls arrive instantly." (the mock's copy).
Three cards and "Continue":

- **Notifications.**
  - Not allowed (not in the mock; built like the battery card): `notifications` in a Cookie6 48 dp
    `tertiaryContainer`, "Notifications" / "Needed to show messages and calls", and "Allow", which shows Android's
    permission dialog.
  - Allowed: the mock's card (Cookie6 48 `primary` with a check, "Notifications" / "Allowed"), reached with the
    check-morph; no buttons.
  - Once Android stops showing the dialog (the owner refused it for good), "Allow" reads "Open settings" and opens
    ZapFast's notification settings.
  - On Android 12 (API 31 and 32, no notification permission): allowed when ZapFast's notifications are on;
    otherwise "Allow" opens ZapFast's notification settings directly.
- **Unrestricted battery.** "Unrestricted battery" / "Required for instant delivery", the rationale "Android pauses
  background apps to save power. Without an exemption, messages can arrive minutes late and calls may not ring.
  ZapFast uses about 2–3% battery a day in the background." (the mock's copy; 2–3% is PRD NFR-5's target, not yet
  measured, item 30), and "Not now" + "Allow".
  - "Allow" shows Android's "Let app always run in background?" dialog (ZapFast declares
    `REQUEST_IGNORE_BATTERY_OPTIMIZATIONS`). Exempt: the card collapses like the notifications card
    ("Unrestricted battery" / "Allowed").
  - "Not now", or refusing the dialog: the card stays, its subtitle reads "Not allowed. Messages may arrive late",
    and only "Allow" remains. The warning chip in Settings waits for item 28 (intent question 2).
- **Microphone, camera, location**, "Asked only when you first use them". Information only.
- **Continue** is always enabled: either permission may be refused (F-ONB-2 and F-ONB-3 ask; they do not require).
  It opens Link.
- Returning to ZapFast from Android's settings re-reads both permissions and updates the cards.
- Which app owns notifications and calls on a phone that also runs the official app (PRD F-NOT-11) is item 16's; it
  will add its own onboarding question.

### Link (`LinkCode-*.png`, `LinkQR-*.png`, F-ONB-4 to F-ONB-6)

Shared header: back arrow, "STEP 2 OF 2", "Link your account", and the connected toggle [Pairing code | QR code],
pairing code selected first. Back returns to Permissions; when the app opened straight on Link, back leaves the app.

Both tabs show the same pairing session: the core always offers the QR, and a pairing code is an extra the owner
asks for. Whichever the primary phone completes links the device. Switching tabs changes only what is shown.

#### Pairing-code tab (F-ONB-4)

- A country field ("Country") and a number field ("Phone number on WhatsApp", digits only, phone keyboard). The
  country field opens a short list (intent question 5): "+91 India" first and selected by default, then +1 United
  States and Canada, +44 United Kingdom, +971 United Arab Emirates, +61 Australia, +65 Singapore, +49 Germany, and
  "Other code…", which takes a country code of 1 to 3 digits.
- The country code and the number together must be 8 to 15 digits (change 004's rule, whose helpers and tests are
  kept and extended). A leading 0 of the number is dropped.
- "Get code" (filled, under the fields; not in the mock) is enabled when the length fits, the core is ready for a
  request (`Unlinked` with a QR or a code shown, see the status table) and no request is pending. While pending it
  shows a loading indicator in place of its label.
- When the code arrives, the code card appears: "ENTER THIS CODE ON YOUR PHONE", the 8 characters as `XXXX-XXXX`, a
  copy button, and "New code in m:ss" counting down the lifetime WhatsApp gives the code (about 3 minutes). The fields
  stay editable.
- **Copy** puts the 8 characters on the clipboard with the haptic "confirm"; on Android 13 and later the clip is
  marked sensitive so Android's clipboard preview hides it (not possible on 12); below 13 a "Code copied" snackbar
  shows.
- **Renewal** (spec question 1):
  - When the countdown ends, or WhatsApp asks for the code to be replaced, ZapFast asks for a new code for the same
    number by itself.
  - The count is automatic renewals since the owner's last own request. After the third, the card reads "Code
    expired" with "Get a new code". Any request the owner makes, or a change of number or country, resets it to 0.
  - If WhatsApp says the code must be renewed by hand, "Code expired" and the button show at once.
  - A renewal due while the core is not ready for a request waits until it is.
  - When the core drops the code (the session ended), the card goes; a new request is the owner's.
- A failed request shows "Couldn't get a code: <reason>" under the number field in `error`. Nothing is retried by
  itself (for example a number that is not on WhatsApp, or a refusal for too many requests).
- Under the card, the four steps: "Open WhatsApp on your primary phone", "Settings › Linked devices › Link a device",
  "Tap “Link with phone number instead”", "Type the code above".
- At the bottom, the status card: a `ContainedLoadingIndicator` (or the status's icon) and the status's words.

#### QR tab (F-ONB-5)

- The QR, drawn from the core's payload, in the mock's white tile with the `bolt` logo in its centre: dark on white
  in both themes, with high error correction so WhatsApp's scanner reads it with the logo.
- Chips: "Brightness boosted" and "Refreshes in m:ss", counting down the lifetime WhatsApp gives the current QR (60
  seconds for the first, 20 for the next five).
- The QR is replaced the moment the core rotates it. After WhatsApp's six QR codes the core starts a new pairing
  session by itself; meanwhile the tile shows a loading indicator and the status's words, and the countdown chip is
  hidden.
- While the QR tab is visible, the screen is held at full brightness. The screen is not kept on: Android's normal
  screen timeout still applies, and with it item 5's 60-second stop.
- "On your primary phone open WhatsApp › Settings › Linked devices › Link a device, then point it at this code."
  Then "WhatsApp is on this same phone?" and "Use a pairing code instead", which switches to the code tab (the mock's
  copy, kept).
- While the status is anything but status 3 (waiting for your phone), the tile shows the status's indicator and
  words in place of the QR.

#### Live status (F-ONB-6)

The words use F-ONB-6's states. The first row that applies sets them:

| # | When (values the bridge sends) | Words | Indicator | Code request |
|---|---|---|---|---|
| 1 | `CoreState.Failed`, or link status `Failed` | "Can't connect: <reason>" | `error` icon | not offered |
| 2 | `CoreState.Stopped` or `Starting`, or link status `Starting` | "Starting…" | loading | not offered |
| 3 | `Unlinked` with a QR or a code shown | "Waiting for your phone…"; while a request is pending, "Asking WhatsApp for a code…" | loading | offered (unless pending) |
| 4 | `Unlinked` with nothing shown, or `Connecting`, `Disconnected` or `LoggedOut` | "Connecting…"; when the app sees no usable network, "Waiting for network" (`wifi_off` icon) | loading | not offered |
| 5 | `Connected` | "Linked" | the indicator morphs into a Cookie9 with `check` | not offered |

- The network check (item 5's monitor) only explains a wait in row 4. It never hides a QR or a code, nor refuses a
  request, when the core shows one: on a network Android cannot validate but that works, linking still works.
- On `Connected` the morph plays (about 600 ms, haptic "confirm"; none with reduced motion), then Syncing opens.
- "Logged out" has no row of its own: the core reports it for an instant before starting again, and the bridge
  keeps only the latest status ([review 08](../../system-review/08-notifications-and-system.md), Problems #2, which
  stays with item 28).

### Syncing (`Syncing-{dark,light}.png`, F-ONB-7)

As DESIGN §11 "Syncing" and the PNG. Words: "You're linked"; "<the owner's number> · shown on your phone as
“ZapFast (Android)”" (intent question 4: the number is shown, on screen only); the card "Syncing recent chats" with
the percentage, a `WavyLinearProgressIndicator`, and "Older messages load from your phone as you scroll."; the button
"Open chats", enabled at once.

- The number is "+<the country code the owner entered> <the rest>" when the account's number starts with that code,
  else "+<digits>". Until the core reports it: "Shown on your phone as “ZapFast (Android)”".
- Progress is the core's percentage (intent question 3); the mock's chat and message counts are left out. The shown
  figure never goes down. Before the first figure the indicator is indeterminate and no figure shows.
- The sync is finished when the core says it stopped syncing (it does after 20 seconds without history): the card
  reads "Recent chats synced" at 100%.
- The SoftBurst behind the check rotates slowly; with reduced motion it does not rotate.
- "Open chats" opens Home. The sync goes on in the background, inside the core the connection service holds.

### Home (until item 7)

Claude's choice (intent question 1). The large title "Chats"; the design system's `ConnectionBanner` with the
connection's words (the same words as item 5's notification); while the history syncs, the Syncing card; and the
design system's `EmptyState`: "Your chats will appear here in a later version." No list, navigation bar or actions.
It has no reference PNG; its Roborazzi images only guard against regressions.

### Shared status words

The link status shown on Link and Home and in item 5's notification comes from one place that screens may use
(`core:data` / `core:model`), together with whether Android sees a usable network, so feature screens never depend
on the service or the bridge.

### The core and the bridge (Platform)

**The bridge passes on what the core already reports:**

- The QR payload, inside `Unlinked`.
- Whether a history sync is running, and its percentage.
- The linked account's phone number (digits only; no JID, LID or name), once connected.

**The fork changes** (by pull request inside the fork, intent question 8):

- **TR-026:** before linking, when the connection to WhatsApp drops, the core clears the QR and the code and starts
  a new pairing session, as it already does after the six QR codes. The statuses stay the existing ones
  (`Connecting`, then `Unlinked` with a fresh QR), so item 5's watchdog, notification and network rule, and the
  desktop app, keep their meaning. A request sent while there is no connection still fails with "Not connected to
  WhatsApp yet"; the screen no longer offers one then.
- The lifetime WhatsApp gives each QR and each pairing code, in seconds, crosses with them.
- When WhatsApp asks for the pairing code to be replaced, the bridge reports it, with a flag saying whether it must
  be renewed by hand.
- The device name shown in the primary phone's Linked devices is "ZapFast (Android)" on Android (today
  "ZapFast (<hostname>)").

**Privacy (F-SEC-8):** the pairing code, the QR payload and the number never appear in a log, an error or a crash
report, nor in the text form (`toString`) of a type that carries them: there they read `<redacted>`. The reason of a
failed code request is shown on screen and never logged; a test checks the bridge's error words carry no number,
code or JID. The number and the code are never written to storage, including Android's saved screen state: after
the process dies, the number field is empty.

### Removed

- Change 004's test link screen, its strings and view model (intent question 7). Its number helpers and their tests
  move to the new Link screen.

## What will not change

- **Item 5's service:** when it runs, its notification and titles, the network rule and the watchdog. Only the first
  start waits for the acknowledgment.
- **Logout and the archive:** a remote logout still wipes the archive and starts linking again (TR-029). "Device
  unlinked", keep or wipe, and Relink are item 28's (F-ONB-8).
- **Settings**, the battery warning chip and the Linked device screen: item 28.
- **How the core links:** the same pairing-code and QR flows; this change adds what the app hears and the TR-026
  restart.
- **Layering:** screens see `core:model` types and `core:data` only, never the bridge or the service (TRD §6.2).

## Rules and edge cases

- **Leaving the app while linking:** not linked, the service stops 60 seconds after ZapFast leaves the screen (screen
  off counts), and the code or QR dies. On return, Link shows "Starting…", then a fresh QR; a code must be asked for
  again.
- **Rotation, dark mode switch, font scale 2.0:** the screens keep the tick, the tab, the number and the code while
  the process lives, and do not clip; long titles wrap.
- **No network at the first open:** Welcome and Permissions work. Link shows "Waiting for network".
- **The primary phone rejects the code:** WhatsApp's answer arrives as a failed request; the error line says why and
  the status goes back to row 3 or 4.
- **The primary phone never answers:** the code's countdown ends and the renewal rule applies; no error line.
- **Two requests quickly:** "Get code" is disabled while one is pending; a request after a code has arrived replaces
  that code.
- **Already linked when Link is shown** (a stale back stack): `Connected` moves on to Home without Syncing.
- **Existing installs** (the OnePlus has change 004's build, unlinked, with an archive and key): the first open shows
  Welcome; the archive and key stay.
- **Logs:** states and counts only, as today.

## Alternatives considered

- **Start the core on the first open, as item 5 does:** reaches WhatsApp before the owner accepts the risk F-ONB-1
  asks them to accept. Waiting costs little: the core's start and first connection run while the owner reads
  Permissions.
- **A new `Disconnected` status before linking (TR-026):** item 5's watchdog treats `Disconnected` as down, so an
  unlinked phone would get forced reconnects and a "can't reach WhatsApp" notification, and the desktop app's login
  screen would change. A `connected` flag on `Unlinked` avoids that but adds a field every reader must check, while
  the stale QR stays on screen. Restarting the pairing session reuses the core's existing path and leaves nothing
  stale.
- **Keep the screen on while the QR shows:** an unattended phone would never sleep, so item 5's 60-second stop would
  never fire and the core would open pairing sessions without end. F-ONB-5 asks only for brightness.
- **No automatic code renewal, or unlimited:** none departs from the mock's "New code in" and makes the owner restart
  every 3 minutes; unlimited keeps asking WhatsApp from an unattended screen. The owner chose 3 (spec question 1).
- **Show the mock's chat and message counts:** the core does not count them during the sync (intent question 3).
- **A Home that looks like an empty chat list (`ChatsEmpty`):** would suggest the chat list exists, and item 7
  would throw it away.
- **Android's permission dialogs alone, without the screen:** F-ONB-2 and F-ONB-3 want a rationale.
- **`FLAG_SECURE` on Link:** a code is useful only to whoever holds the primary phone and expires in minutes; screen
  protection is item 23's.
- **Keep the service running longer while a code is shown:** the owner enters the code on the primary phone
  (D-07), so ZapFast stays on screen; not needed.

## Risks and limits

- **The real account (R-1).** Linking adds ZapFast to the owner's linked devices; the hands-on run does it with the
  owner present, entering their own code. Nothing else is sent, changed or deleted.
- **The owner's number on screen.** Syncing and the number field show it; repository screenshots use the mocks'
  fake data only, and hands-on screenshots are not kept (CLAUDE.md, Safety).
- **The code on the clipboard** can be pasted elsewhere; it expires in about 3 minutes, and on Android 12 the
  clipboard preview shows it.
- **Full brightness** uses more battery while the QR tab is on screen; it ends with the tab or the screen timeout.
- **The battery exemption** may not lift every restriction of the owner's ROM (PRD R-3); item 30's soak measures it.
- **A fork change** (the TR-026 restart, the lifetimes, the refresh signal, the device name) must pass the fork's
  tests and keep the desktop app compiling.
- **Automatic renewal** asks WhatsApp at most 3 times after each request the owner makes.

## Acceptance criteria

| ID | When | Then | Checked by |
|---|---|---|---|
| AC-1 | First open after a fresh install | Welcome; no connection service and no core start until "Get started"; "Get started" disabled until ticked | Unit tests (start routing; the start decision); hands-on, OnePlus |
| AC-2 | "Get started" with the box ticked | Acknowledgment stored; the service starts; Permissions opens; after the app restarts it opens on Link | Unit test; hands-on, OnePlus |
| AC-3 | Each row of "Where the app opens", and linked without an acknowledgment | The screen the table names; Home | Unit test |
| AC-4 | Notifications card: not allowed, allowed, refused for good, Android 12 on and off | The forms as specified; "Open settings" once the dialog no longer shows; API 31/32 by unit test only | Unit tests (card state); hands-on, OnePlus |
| AC-5 | Battery card: Allow, Not now, refused in the dialog | Collapsed "Allowed", or "Not allowed. Messages may arrive late"; Continue works in every case | Unit test; hands-on, OnePlus |
| AC-6 | Each row of the live-status table, and no usable network together with `Unlinked` with a QR, pending, and `Connecting` | The table's words, indicator and code-request column; the QR and the request stay offered without a usable network | Unit test (state → status) |
| AC-7 | Number entry: 7 digits; 8; 15; 16; leading 0; "Other code…" with 4 digits | "Get code" enabled only for 8 to 15 in total; the 0 dropped; the other code limited to 3 digits | Unit test |
| AC-8 | A code arrives; its countdown ends; 3 renewals; a manual request after them; a number change; a by-hand refresh; a renewal due while not ready; the core drops the code | `XXXX-XXXX` and the countdown; a new request for the same number each time up to 3; then "Code expired"; the count reset by the manual request and the number change; the button at once on a by-hand refresh; the renewal sent when ready; the card gone | Unit test (fake clock, fake core) |
| AC-9 | Copy | The clipboard holds the 8 characters, marked sensitive on API 33 and later | Unit test (Robolectric); hands-on |
| AC-10 | QR tab: a QR arrives, rotates, the six are spent | The QR drawn from the payload, replaced on rotation, the countdown from its lifetime; then the status's words in the tile | Unit test (fake core); hands-on, OnePlus |
| AC-11 | QR tab visible, then left | Full brightness while visible, given back after; the screen is not kept on | Unit test (window attributes, Robolectric); hands-on |
| AC-12 | Before linking, the connection drops | The fork clears the QR and code and starts a new session; Link shows "Connecting…" with no request offered, then a fresh QR | Rust test in the fork; unit test (fake core) |
| AC-13 | `Connected` while on Link | The morph to the check, then Syncing; reduced motion: no morph | Unit test; hands-on |
| AC-14 | Syncing: no figure yet; 62%; a lower figure after it; sync stopped; number known or not, with the entered code or another | Indeterminate; "62%" and the bar; still 62%; "Recent chats synced" 100%; the number line as specified, or the line without the number | Unit test (fake core) |
| AC-15 | "Open chats"; a later open while linked; the link lost while on Home | Home; Home; Link | Unit test; hands-on |
| AC-16 | Navigation and saved state: back from each screen (Link opened directly too); rotation on each screen; tab switch with a code shown; a stale Link while connected; return from Android's settings; process death on Link | As "Rules and edge cases" and each screen say; after process death the number field is empty and no code shows | Unit tests (view models, Robolectric) |
| AC-17 | Welcome, Permissions, LinkCode, LinkQR, Syncing in dark and light at 390×844 dp, density 2 | Roborazzi images match `docs/design/screens/` per DESIGN §13 (within 4 dp); Home recorded too; the owner compares them with the PNGs and approves | Roborazzi; the owner |
| AC-18 | The same screens at font scale 2.0 and in AMOLED | Nothing clips or overlaps | Roborazzi |
| AC-19 | The bridge: `Unlinked` with QR and lifetimes, the code refresh and its flag, sync running and percent, the number; text forms; failed-request words | All mapped; code, QR and number read `<redacted>` in every text form; the error words carry no number, code or JID | Rust tests in `zapfast-ffi` and the fork; Kotlin unit test |
| AC-20 | The device name on Android | "ZapFast (Android)" in the primary phone's Linked devices | Rust test in the fork; hands-on |
| AC-21 | Change 004's test screen | Gone with its strings and view model; the debug app opens on onboarding | Unit test (start routing); a search of the sources for its strings finds none |
| AC-22 | The OnePlus, first open over the installed change 004 build (spec 006 AC-2, revised) | Welcome; after "Get started" the service starts once and Link reads "Starting…", then "Waiting for your phone…" with a QR; the old archive and key still open | Hands-on, OnePlus; logcat |
| AC-23 | The owner links the OnePlus with a pairing code (spec 006 AC-12); at Permissions the owner taps "Not now" on the battery card | Link reads "Waiting for your phone…", "Asking WhatsApp for a code…", "Waiting for your phone…", "Connecting…", "Linked"; the morph; Syncing with progress; Home; the preference reads linked; the primary lists "ZapFast (Android)", and its scanner reads the QR before the code is entered | Hands-on, OnePlus, the owner's account |
| AC-24 | Spec 006 AC-16, right after AC-23, without the battery exemption | As spec 006 AC-16 states it | Hands-on, OnePlus; logcat |
| AC-25 | Then the exemption is granted in Android's settings, and spec 006 AC-5 is run | As spec 006 AC-5 states it | Hands-on, OnePlus |
| AC-26 | Spec 006 AC-13 | As spec 006 states it | Hands-on, OnePlus; logcat |
| AC-27 | Spec 006 AC-14 | As spec 006 states it | Hands-on, OnePlus |
| AC-28 | Spec 006 AC-15 | As spec 006 states it | Hands-on, OnePlus |
| AC-29 | Spec 006 AC-17 | As spec 006 states it | Hands-on, OnePlus |
| AC-30 | Spec 006 AC-18 | As spec 006 states it | Hands-on, OnePlus |
| AC-31 | Any run above, with a marker text the owner sends in a chat they name (spec 006 AC-19) | logcat has no message contents, phone number, JID, key, pairing code, QR payload, network name or IP address from the app | Hands-on, as change 004 AC-9 |
| AC-32 | All checks in CLAUDE.md, "Commands" | Pass; nothing in CI reaches WhatsApp | Commands; CI |

## Concerns

- **Spec 006 changes.** Its AC-1 (the service and core start on the first open) and AC-2's expectation become AC-1
  and AC-22 here; the owner agreed (spec question 2). Spec 006 gets a dated line under its Revisions.
- **The mock shows a US number and "+1"**; F-ONB-4 says the default is +91. The PRD wins on behaviour (DESIGN
  §1.2): the screenshots use the mock's fake US number with "+1" selected; the app defaults to +91.
- **Not in the mock:** the not-yet-allowed notifications card, "Get code", "Code expired", the status rows other
  than "Waiting for your phone…", Home. They use the same components and tokens.
- **The fork's desktop app** gains the TR-026 restart too (its login screen sees a fresh QR instead of a stale one).
  This adds one behaviour difference from upstream to each upstream sync (D-06).

## Questions for the owner

1. **Automatic pairing-code renewal.** Up to 3 automatic new codes for the same number while Link is shown, then a
   "Get a new code" button. Is 3 right, or do you want a different limit (0 means never automatic)?
   **Answer (owner, 2026-12-06):** 3 is right.
2. **No connection before the acknowledgment.** The first open starts nothing until "Get started", which changes item
   5's AC-1. Agreed?
   **Answer (owner, 2026-12-06):** agreed.
3. **Spec 006 AC-16 in the hands-on run** (it needs the battery exemption off). Tap "Not now" on the battery card,
   link, run AC-16, then grant the exemption from Android's settings and run the rest?
   **Answer (owner, 2026-12-06):** yes, as proposed (EGM escalation C12).

## Revisions

- 2026-12-06 (owner, plan EGM escalation P3): AC-1 is checked by unit tests of the start routing and of the
  service-start decision, and the emulator walk, instead of an instrumented test (the app has no instrumented or
  Hilt test set-up).
- 2026-12-07 (owner, TR-032: no emulator on the development machine any more): every "hands-on, emulator" check
  (AC-1, AC-2, AC-4, AC-5, AC-10, and AC-1's walk above) runs on the OnePlus in the owner's hands-on session, before
  the owner links; the instrumented tests run through `scripts/phone-tests.ps1`.
