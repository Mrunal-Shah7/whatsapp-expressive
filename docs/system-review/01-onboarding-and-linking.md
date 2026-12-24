# 01. Onboarding and linking

_2026-12-07, from the code of change 007 (TR-030) and its tests; not yet walked on the phone (see "Not yet checked").
Marks: see [README.md](README.md)._

## Planned changes

| Change | Kind | What will change | Triage | State |
|---|---|---|---|---|
| [027-expressive-onboarding](../changes/027-expressive-onboarding/spec.md) | full | Buttons change shape under the finger, screens move from the side, a haptic when the first sync completes, the pairing code and the QR tab whole at every font size | TR-054 | merged (PR 125) |
| [024-scheme-and-contrast](../changes/024-scheme-and-contrast/spec.md) | full | Vivid colours; an outline on the cards at raised contrast | TR-051 | merged (PR 61) |
| [023-expressive-foundation](../changes/023-expressive-foundation/spec.md) | full | The Link tabs become a button group with a haptic; the linked and copied haptics play once, not again on rotation | TR-050 | merged (PR 47) |
| [020-expressive-overhaul](../changes/020-expressive-overhaul/spec.md) | full | Step 3c, change 027 (after step 2a): M3E buttons with press shapes, Link tabs as a button group, haptics on linking and sync, emphasized title | TR-045, TR-054 | done: every step merged (PR 41 to PR 125) |
| Build order #6 | full | Onboarding and linking (pairing code, QR, link status, sync progress) | TR-030 | building ([007](../changes/007-onboarding/intent.md)) |
| Build order #7 | full | A linked install and Syncing's "Open chats" open Chats; the placeholder Home is removed ([change 015](../changes/015-chat-list/build.md)) | TR-038 | merged (PR 28) |
| [044-settings](../changes/044-settings/spec.md) (build order #28) | full | Linked device with Link again and Unlink; keep or wipe the chats, never wiped unasked; "Device unlinked" state (F-ONB-8, F-SET-7, TR-029) | TR-072 | plan part 1 agreed |
| [031-message-notifications](../changes/031-message-notifications/spec.md) (build order #16) | full | After linking, the chat list asks once which app announces messages when the official app is installed (F-NOT-11, instead of an onboarding step) | TR-058 | spec accepted (PR 67); plan part 1 agreed |

The order and what each item covers: [docs/README.md, "Build order"](../README.md#build-order).

## What it is for

First run and the link to WhatsApp: the risk acknowledgment, notification and battery permissions, linking as a companion device by pairing code (the primary path) or QR, the initial history sync, and what happens when the device is unlinked ([PRD §9.1](../../PRD.md#91-onboarding-and-linking-onb), D-07). Unlink and relink from Settings also live here ([PRD §9.17](../../PRD.md#917-settings-set), F-SET-7).

## Who uses it, and where

- **People:** the owner, the only user ([PRD §4.1](../../PRD.md#41-user)).
- **Screens:** Welcome, Permissions, Link (code and QR tabs) and Syncing, in `android/feature/onboarding`; once
  linked, the app's main shell (`MainKey`, drawn by the app's `MainShell`, change 015) [code]. Unlinked and LinkedDevice come with item 28. Reference PNGs:
  `docs/design/screens/<Name>-{dark,light}.png`; specs: [DESIGN.md §11](../design/DESIGN.md).
- **Code:** `OnboardingHost` (Navigation 3 `NavDisplay`) inside `MainActivity`; one view model per screen;
  `LinkRepository`, `AcknowledgmentStore` and `ConnectionStarter` from `core:data` [code].

## How it works

- **Where the app opens:** linked → the main shell (Chats); else acknowledged → Link; else Welcome (`startKey`). The back stack is
  rebuilt from these two stored flags at each start, not saved [tested: `OnboardingKeysTest`,
  `OnboardingViewModelTest.theStackStartsWhereTheFlagsSay`].
- **Nothing reaches WhatsApp before the acknowledgment:** `MainActivity` starts the connection service only when
  acknowledged or linked (`shouldStartService`) [tested: `StartPolicyTest`].
- **Welcome:** the "Unofficial client" card with "I understand the risk"; "Get started" works only when ticked,
  stores the acknowledgment (`onboarding.pb`), starts the service and opens Permissions. Unticking later does not
  withdraw it [tested: `WelcomeViewModelTest`].
- **Permissions:** two cards, read again on every resume. Notifications: Android's dialog on API 33 and later while it
  can still be asked, otherwise Android's notification settings. Battery: Android's "Let app always run in
  background?" dialog; "Not now" marks it declined and Continue stays enabled. Microphone, camera and location are
  asked later, at first use [tested: `PermissionsStateTest`, `RoutesTest.aResumeReadsThePermissionsAgain`].
- **Link, code tab:** country (list plus "Other code…", 1 to 3 digits) and number (digits only; a leading 0 is
  dropped). "Get code" needs 8 to 15 digits in total and a core ready for a request. A code shows with its countdown
  (the lifetime WhatsApp sends, else 180 s) and a copy button; the clipboard entry is marked sensitive. At 0 the
  same number is asked again, at most 3 times after each request the owner makes, then "Code expired" with "Get a
  new code". A failed request shows its error and is never retried by itself. A code that answers a request for a
  number changed since is not shown, and "Get code" works again (TR-069) [tested: `PhoneNumberTest`,
  `CodeRenewalTest`, `LinkViewModelTest`, `RoutesTest.theCopiedCodeIsMarkedSensitive`].
- **Link, QR tab:** the core's QR as black on white with a 4-module quiet zone and the bolt badge, rotating as the
  core sends new ones, with "Refreshes in 0:ss" when the lifetime is known. The screen is at full brightness while
  this tab shows and goes back after; it is never kept on [tested: `QrMatrixTest`, `LinkViewModelTest.qrRotatesAndCountsDown`,
  `RoutesTest.brightnessIsRaisedOnlyWhileTheQrShows`].
- **Status card:** one line from the core's state, the usable network and a pending request: Starting, Waiting for
  your phone, Asking for a code, No network, Can't connect (with the core's reason), Linked (check morph and a
  haptic, once: `LinkViewModel.linkedOnce`) [tested: `LinkStatusLineTest`, `StatusMorphTest`,
  `RoutesTest.linkingConfirmsOnce`].
- **At raised contrast** (change 024) each card and the country list get a thin line, in the app's own vivid colours
  [tested: `OnboardingScreenshotTest`].
- **The tabs** are a `ZapButtonGroup`: a pressed one widens, a tap that changes the tab ticks [tested: `ButtonGroupTest`].
  Their contents fade in the same place; the status card fades with the code tab (change 027) [tested: `LinkMotionTest`].
- **From screen to screen** (`OnboardingScreens`, change 027): steps slide in from the side and back; the main screens fade.
  While screens move none takes a tap: a screen takes taps once its lifecycle is RESUMED, never by its transition's own
  state, which can stay "running" for good and would lock the user out. A step is taken once (`navigate`, `backFrom`)
  [tested: `OnboardingMovesTest`, `OnboardingWalkTest`, `OnboardingViewModelTest.aStepIsTakenOnce`].
- **The code card** opens from the place of "Get code"; every other change of it is at once. The code is always whole on one
  line: its letters shrink where it does not fit. The refresh icon turns once when the QR code on screen is replaced (change
  027) [tested: `LinkMotionTest`, `ReadableTest`].
- **What is felt:** the risk tick, a tab, copy, linking, and the end of a first sync seen running while "You're linked" is
  watched, once (`SyncingViewModel.completed`) [tested: `RoutesTest`, `SyncingViewModelTest`].
- **The large shapes** on Welcome and "You're linked" turn into a circle under a finger (`ZapHero`) [tested: `ZapHeroTest`].
- **Before linking, when the connection drops** while a QR or code shows, the core (fork, change 007) clears them and
  starts a new pairing session; Link shows "Connecting…", then a fresh QR; a code must be asked for again [code:
  `core/zapfast/src/backend/worker.rs`; fork tests].
- **Linked:** Link waits about 700 ms for the morph, then replaces itself with Syncing; if the first state seen is
  already linked it goes to the chats [tested: `LinkViewModelTest.connectedMovesToSyncing`,
  `.firstSeenConnectedGoesToTheChats`].
- **Syncing:** "You're linked", the number as typed (country code apart) and the device name "ZapFast (Android)",
  the core's percentage on a wavy bar that never goes down, 100% when the core says the sync stopped (or after 20 quiet seconds when nothing is syncing); "Open chats"
  replaces the stack with the main shell [tested: `SyncingViewModelTest`, `DisplayNumberTest`].
- **The main shell:** when the link is lost with the shell on top, Link replaces it [tested:
  `ViewModelsTest.theLinkLostOnTheChatsOpensLink`]. Change 007's placeholder Home is gone (change 015).
- **Data:** `onboarding.pb` (one flag: acknowledged) and item 5's `connection.pb` (linked). Nothing typed on Link is
  saved with the screen [tested: `AcknowledgmentStoreTest`, `RoutesTest.aRestoredLinkKeepsNoNumber`].

## Rules it enforces

- No connection to WhatsApp before the acknowledgment, unless already linked [tested: `StartPolicyTest`].
- A code request only for 8 to 15 digits, only when the core takes one, never repeated after a failure [tested].
- At most 3 automatic renewals per request of the owner's [tested: `CodeRenewalTest`].
- The number, the code and the QR never appear in a state's text form or in logs [tested:
  `LinkViewModelTest.textFormsHideTheNumberAndTheCode`, `PairingTest`; logcat search pending, AC-31].
- The QR is drawn in fixed black and white, never the scheme's colours [code: `QrTile.kt`].

## Problems found

| # | Problem | Status |
|---|---|---|
| 1 | When the primary phone removes the linked device (or after about 14 days without it, PRD R-9), the core clears the archive at once and starts linking again; PRD F-ONB-8 wants it kept or wiped at the owner's choice. Item 5's always-on service makes this happen unattended (`core/zapfast/src/backend/worker.rs`, `on_logged_out`) | Open, TR-029; item 28 (F-ONB-8) |
| 2 | Numbers show as plain digits ("+1 4155550132"); the mocks group them ("+1 415 555 0132"). The spec does not ask for grouping, and grouping every country needs a phone-number library | Open, noted in change 007's build note |
| 3 | The pairing code loses its last letter from 115 % font and its last two at 200 %: one line that does not shrink (measured in a test, 2026-12-23) | Fixed, change 027 |
| 4 | Changing the number while a code request is on its way leaves "Get code" blocked until an error or a new pairing session (read in the code) | Fixed, TR-069 ([change 041](../changes/041-get-code-after-changed-number/build.md)) |

## Questions

None open. Answered by the owner on 2026-11-29:

- ZapFast runs on a second phone (Phone 2) that also has the official app linked as a companion; both QR and pairing code
  work there, and pairing code stays the default tab (TR-012). [confirmed]

## How to test it

Unit and Robolectric tests in `android/feature/onboarding/src/test` (`.\gradlew test`); images in
`android/feature/onboarding/src/test/snapshots` (`verifyRoborazziDebug`). Hands-on: change 007's plan, steps 9 and 11,
on the OnePlus with the owner, who types their own number and enters the code. Test data: the mocks' fake number and
code (DESIGN §12). Checklist: none yet.

## Not yet checked

- Every hands-on step: linking the real account by code and by QR, the airplane-mode restart, the battery dialog,
  rotation, and the logcat search (change 007, AC-22 to AC-31).
- The copy's behaviour below API 33 (Robolectric runs at 35 only).
