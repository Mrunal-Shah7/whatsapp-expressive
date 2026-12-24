# Intent: settings screens

**Status:** Accepted (owner, 2026-12-24)
**Triage:** [TR-072](../../triage.md) · **Raised by:** Owner · **Written:** 2026-12-24 by Claude, with the owner
**From:** [PRD §9.17](../../../PRD.md#917-settings-set) F-SET-1, F-SET-3 to F-SET-5, F-SET-7 to F-SET-13;
[PRD §9.1](../../../PRD.md#91-onboarding-and-linking-onb) F-ONB-8; [PRD §11.7](../../../PRD.md#117-settings),
[§8](../../../PRD.md#8-information-architecture-and-navigation); [TRD §5.3](../../../TRD.md#53-commandevent-coverage-ffi-surface)
("Profile/contacts", "Link", "Storage/net"), [§12.3](../../../TRD.md#123-runtime-protections),
[§14](../../../TRD.md#14-logging-diagnostics-and-error-handling); DESIGN §11 "Settings", "Profile", "Appearance",
"Notifications", "Storage", "LinkedDevice", "About", "Unlinked", §14 (the Settings and Appearance PNGs predate the
text), `screens/Settings-*.png`, `screens/Profile-*.png`, `screens/Appearance-*.png`, `screens/Notifications-*.png`,
`screens/Storage-*.png`, `screens/LinkedDevice-*.png`, `screens/About-*.png`, `screens/Unlinked-*.png`;
[TR-029](../../triage.md) (the archive wiped on logout)
**Build order:** 28

<!-- Status becomes: Accepted (owner, YYYY-MM-DD) | Rejected (owner, date): reason | Superseded by change NNN.
     Why and for whom. No solution design, no file names. -->

## Problem

ZapFast has no Settings. The tab is a placeholder; item 23 (spec in review, PR 97) turns it into a short list with
only Privacy and App lock and leaves the rest to this item. So today the owner cannot:

- change their own name, About or profile photo, or even see them, from ZapFast;
- pick Light, Dark or System, or AMOLED black: the app always follows the system with AMOLED off (change 005), though
  the theme and AMOLED surfaces are built and tested (change 024);
- turn off the doodle background, make Enter send, or see whether archived chats stay archived;
- see how much space ZapFast's media takes, clear it, or change what downloads by itself: item 12's rules (photos on
  Wi-Fi and so on) are fixed, with no limit, "until item 28" (spec 019);
- see whether the background connection is healthy or battery-restricted outside onboarding (item 6 left the
  warning chip to this item), or reach the notification switches from inside ZapFast;
- see the link to the phone, unlink, or link again on purpose. Worse, **when the phone removes ZapFast, or after
  about 14 days without the phone, the core wipes the whole archive at once with nobody asked**, and the always-on
  service (item 5) makes that happen unattended. PRD F-ONB-8 wants a "Device unlinked" screen and the archive kept
  or wiped at the owner's choice. This is [TR-029](../../triage.md), open since 2026-12-02 and assigned to this item;
- use a proxy, export logs to diagnose a problem, or see the version, the core's commit and the open-source licences.

Earlier items left these places for this one (checked on `main` and the open pull requests, 2026-12-24):

- **Item 5** (spec 006) and **item 6** (spec 007): Unlink, Relink, "Device unlinked" with keep or wipe, and the battery
  warning in Settings (intent 007, question 2: "Wait for item 28"). System review 08 problem 2 ("Logged out"
  practically never shows) is assigned here with TR-029.
- **Item 2a and 2b** (specs 005 and 024): the stored theme choice and AMOLED come with Settings › Appearance.
- **Item 10** (spec 018): the proxy (F-SET-8); and previews for received links that came without one were postponed to
  this item (spec 018, question 1).
- **Item 12** (spec 019): the auto-download policy and "Clear media cache" (F-SET-5).
- **Item 16** (spec 031): Settings › Notifications with its switches, the message-preview switch (F-SET-4) that picks
  which of its two notification versions shows, the same "which app announces messages" choice as its one-time sheet,
  and the battery warning.
- **Item 17** (spec 032): the "Keep chats archived" row (F-SET-13; the owner chose to show the phone's setting with no
  Change, intent 032 question 4) and a Settings row for Labels.
- **Item 18** (spec 033): Settings › Starred, and the own-avatar chip on the chat list's search bar, left off "until
  item 28, with somewhere to go".
- **Item 19** (spec 034): changing and removing the GIPHY key move from the GIFs tab to Settings (spec question 16).
- **Item 21** (spec 036): the owner's own profile and About; the "You" chat's header opens nothing until this item
  (spec question 7).
- **Item 23** (PR 97, in review): the Settings tab's Privacy and App lock rows, which this item builds around; its
  Blocked screen reuses Privacy's look until Settings is built. Two-step verification and linked devices other than
  this one are left out of item 23.
- **Item 25** (spec 040): Settings › Notifications shows the same which-app-rings choice; the ringtone stays in
  Android's channel settings, which this item links to; the decline-with-a-message texts "can be changed in item 28"
  (intent 040, question 5).

The core has most of it. Not desktop-only, checked at the submodule's commit `f3e6f0b`: `SetProfile` (name and
About) and `SetProfilePicture` with a saved or failed result; `Me` with the account's number, name and About;
`LoadStorageStats` and `ClearMediaCache` (photos, videos, stickers and other files in the media cache, never the
archive); `SetHistoryPrefetch` (the background fetch of older history, off unless asked); `SetKeepChatsArchived`;
`SetProxy` (HTTP, SOCKS5 and SOCKS5h with an optional user and password, applied to the WhatsApp connection and the
core's own downloads, then a reconnect); `Unlink`, `Relink` and `StartOverArchive`. Of these, only the account's
number crosses the bridge today: every other one is listed as not exposed. What the core cannot do: keep the archive
on a logout (it clears it in the same step), measure the link's latency (F-SET-12 is marked VERIFY in the PRD, and
nothing in the core measures it), or remove the owner's own photo (it removes only a group's).

The PRD's words:

> **F-SET-1** (P0) Profile: Photo (crop/edit), name, about; own phone number (read-only)
>
> **F-SET-3** (P0) Chats & appearance: Theme: System / Light / Dark; **AMOLED black** toggle; doodle background on/off;
> font size follows the system; Enter-to-send toggle (off by default)
>
> **F-SET-4** (P0) Notifications: Global on/off per category (opens the system channel settings), message preview
> on/off, Battery-exemption status
>
> **F-SET-5** (P0) Storage & data: Storage usage breakdown (core `StorageStats`), clear media cache, auto-download
> policy (F-MED-2), history prefetch toggle (core `SetHistoryPrefetch`)
>
> **F-SET-7** (P0) Linked device: Link status, device name, **Unlink** (with keep/wipe local data), **Relink**
>
> **F-SET-8** (P1) Network: Proxy (SOCKS5/HTTP; core `SetProxy`)
>
> **F-SET-9** (P0) Starred, Labels: Entry points
>
> **F-SET-10** (P1) Diagnostics: Export redacted logs (zip via the share sheet), connection details, core version and
> commit
>
> **F-SET-11** (P0) About: App version, core (zapfast) commit, licenses (open-source notices), the
> unofficial-client disclaimer
>
> **F-SET-12** (P1) Linked device: Shows the connection latency, for example "Connected · 38 ms" **[VERIFY@M0: core
> support]**
>
> **F-SET-13** (P1) Chats & appearance: "Keep chats archived" switch (the core setting of F-ORG-4) and a "Text size"
> row that opens the system font settings
>
> **F-ONB-8** (P1) When the account is logged out remotely, show a full-screen "Device unlinked" state with
> **Relink**, and keep or wipe the local archive at the user's choice.

F-SET-2 (Privacy) and F-SET-6 (App lock) are item 23's; this item only places their rows. F-SEC-9 (the "Archive key
lost" screen) is already built (item 6).

## Proposed outcome

- **Settings.** The tab as DESIGN "Settings" says: the title with a search, the profile card (photo, name, About and
  the link state), then three groups: Privacy, Chats & appearance, Notifications; Storage & data, App lock, Linked
  device, Network; Starred, Labels, Diagnostics, About. Item 23's two rows keep their screens.
- **Profile.** The owner's photo (pick, crop and set), name and About, edited here and sent to WhatsApp; the number
  shown, not editable. The "You" chat's header and the chat list's own-avatar chip lead here.
- **Chats & appearance.** Light, Dark or System with an AMOLED black switch, kept on this phone; the doodle background;
  Enter key sends; Text size (Android's font settings); Keep chats archived as the phone has it; the GIPHY key.
- **Notifications.** Whether the background connection is healthy, with a fix when the battery is restricted;
  message previews on or off; the Chats, Groups, Incoming calls and Missed calls switches, each opening Android's own
  page; which app announces messages and calls.
- **Storage & data.** How much space ZapFast's media and chats take, Clear cache, what downloads by itself on Wi-Fi
  and on mobile data, and fetching older history in the background.
- **Linked device and "Device unlinked".** The link's state and this device, Link again and Unlink. Unlinking, or the
  phone removing ZapFast, asks whether to keep the chats on this phone or wipe them, and **the archive is never wiped
  without that answer**.
- **Network.** A proxy for everything ZapFast sends.
- **Diagnostics and About.** Connection details and an exported, redacted log bundle to share; the version, the core
  and WhatsApp-library revisions, the open-source licences and the unofficial-client disclaimer.

The owner would notice it the first time the phone drops ZapFast and the chats are still there, with a choice, or
the first time they switch ZapFast to AMOLED black without changing the whole phone's theme.

## Affected users and systems

- **Users:** the owner, on the OnePlus Nord CE 4 and the Moto, setting ZapFast up the way they like it, and keeping
  their history when the link to the phone ends.
- **Modules:** [09 Settings, privacy and security](../../system-review/09-settings-privacy-and-security.md) (the Settings
  tab and its screens), [01 Onboarding and linking](../../system-review/01-onboarding-and-linking.md) (Linked device,
  Unlink and Relink, "Device unlinked", keep or wipe), [08 Notifications and system integration](../../system-review/08-notifications-and-system.md)
  (the notification rows, the battery status, the preview switch, problem 2),
  [04 Media, voice and expressions](../../system-review/04-media-voice-and-expressions.md) (auto-download, the media
  cache, the GIPHY key), [02 Chat list and organization](../../system-review/02-chat-list-and-organization.md) (the
  own-avatar chip, Keep chats archived, Labels and Starred entries), [03 Conversation and messaging](../../system-review/03-conversation-and-messaging.md)
  (the doodle background, Enter sends, the "You" chat's header), [10 Platform](../../system-review/10-platform.md) (the
  bridge's new commands and events, the stored preferences, the fork change, the proxy, logs and licences).
- **Outside systems:** WhatsApp's servers and the owner's primary phone. A name, About or photo change is seen by the
  owner's contacts; Unlink removes ZapFast from the phone's Linked devices; a proxy carries all of ZapFast's
  traffic. Android's notification, battery and font settings, opened from here. The share sheet, for the diagnostics
  bundle.

## Constraints

- **Documents now, build later** (owner, 2026-12-22): only the intent, spec and plan are written now. The plan's part
  1 (bridge, data and core work, no screens) is written after the spec; part 2 (the screens) after the overhaul steps
  it touches: step 3b (the shell and the chat list, merged in PR 100) and step 3c (onboarding, TR-054, change 027:
  "Device unlinked" and "Link again" lead into its Link screen). It is built in the owner's own Claude Code session.
- **Needs** (build order): items 16 and 23, whose screens and switches this item points to. It also meets:
  - **Item 23** (TR-066, spec in review): its Settings tab with Privacy and App lock. This item builds the rest of the
    tab around those two rows and does not change their screens. If item 23 is built first, its plain list grows into
    this one; if this item is built first, it leaves Privacy and App lock out until item 23 adds them.
  - **Item 16** (TR-058, plan part 1 agreed): its notification channels, the two notification versions and the
    which-app choice; this item adds the Settings rows and the preview switch, not new channels.
  - **Item 25** (TR-068, spec accepted): the Incoming calls and Missed calls channels and its which-app choice.
  - **Item 12** (merged) and **items 13, 14, 19**: what downloads by itself, and the media cache those items fill.
    Item 19's GIF previews are the one network call Kotlin makes (TRD §12.3), so the proxy must reach them.
  - **Item 17** (plan part 1 agreed), **item 18** (plan part 1 agreed): the Labels and Starred screens this item only
    opens; the chat list's search bar.
  - **Item 21** (plan part 1 agreed): the contact info screen whose look Profile shares, and the "You" chat.
  - **Item 27** (chat export, written in parallel): its allow-export setting (F-EXP-*) is item 27's to place; the spec
    agrees the row with it.
  - **Items 26, 29 and 30** (written in parallel): nothing in common found yet beyond item 29's empty, error and
    offline states for these screens.
  - **The fork.** Items 13 and 14, 16, 18, 19, 20, 21, 23, 24 and 25 each plan a fork pull request, most of them in
    the core's command and event lists and its worker. This item's fork change (question 9) is cut from the fork's
    `android-core` after those that are merged when it is built, in one pull request, and the plan names the order.
- **The real account.** A name, About or photo change is seen by the owner's contacts; Unlink and Relink are on
  CLAUDE.md's list of steps that need the owner's go-ahead in that session; a wipe cannot be undone. Hands-on runs
  follow question 14. CI and screenshot tests use `FakeCoreBridge` and DESIGN §12 sample data only.
- **ZapFast-only settings stay on this phone** (TRD T-19, DataStore): the theme, AMOLED, the doodle background, Enter
  sends, auto-download and the preview switch change nothing on the phone or the account. Settings the account holds
  (name, About, photo, Keep chats archived) are read from and written to WhatsApp.
- **Secrets:** a proxy password is kept like the GIPHY key, encrypted with the Android Keystore (TRD §12.2), never
  logged and never in the diagnostics bundle.
- **The diagnostics bundle** never holds the archive, message text, phone numbers, JIDs, keys or QR and pairing
  payloads (PRD F-SEC-8, TRD §12.4, §14), whoever it is sent to.
- **What must not change:** item 23's Privacy and App lock screens and item 16's and 25's notification channels; the
  rule that the background connection keeps running (F-NOT-1, D-12); the layering rules (TRD §6.2); the vivid scheme
  from the phone's colours, with no colour picker of ZapFast's own (PRD D-16, owner 2026-12-15).
- Names, numbers and message text never go into logs, fixtures, screenshots or commits (PRD F-SEC-8).

## Open questions

For the owner, in one message. Each has a recommendation.

1. **The Settings tab.** Build it as DESIGN's text has it (not the older PNG): the title with a search that finds a
   row by its name and opens it; the profile card with the photo, name, About and a link chip ("Connected",
   "Connecting…"); then the three groups [Privacy, Chats & appearance, Notifications], [Storage & data, App lock,
   Linked device, Network], [Starred, Labels, Diagnostics, About]. A row whose screen is not built yet when this item
   is built is left out, not shown dead. Recommendation: yes.
    **Answer (owner, 2026-12-24):** Yes.

2. **Profile.** Name and About edited in place and sent to WhatsApp, each showing an error and going back if WhatsApp
   refuses; the number shown, not editable; the photo picked with Android's photo picker, cropped square and set. The
   core cannot remove the owner's own photo: add Remove photo to this item's fork change if the WhatsApp library can
   do it (the spec checks), and leave it out otherwise. The "You" chat's header (item 21) and the chat list's
   own-avatar chip (item 18) open Profile and Settings. Recommendation: yes.
    **Answer (owner, 2026-12-24):** Yes.

3. **Chats & appearance.** Three theme tiles (Light, Dark, System) and an AMOLED black switch that applies whenever
   the theme is dark; "Colors follow your wallpaper", with no colour choice. Then: Doodle background (on), Enter key
   sends (off), Text size (opens Android's font settings), Keep chats archived shown as the phone has it with "Change
   it on your phone" (your answer to intent 032, question 4), and a "GIF search" row with Change key and Remove key,
   which leave the GIFs tab's menu (your answer to spec 034, question 16). Recommendation: yes.
    **Answer (owner, 2026-12-24):** Yes.

4. **Notifications.** A status card: "Background connection is active", or, when Android restricts ZapFast's battery,
   a warning with a button to allow it (item 6's warning chip lives here, and as a line under the profile card). Then
   "Show previews" (on; off makes every message notification read "New message", as item 16's locked version does);
   Chats, Groups, Incoming calls and Missed calls, each opening Android's page for that channel, sound and vibration
   included; and "Which app announces", with the same choice and buttons as items 16 and 25's one-time sheets. Muted
   groups stay silent, with no mention override (your answer to spec 031, question 3). Recommendation: yes.
    **Answer (owner, 2026-12-24):** Yes.

5. **Decline with a message.** Item 25's four preset replies "can be changed in item 28". Add a "Quick replies" row
   under Notifications › Calls that edits the four texts, with Reset to put them back? Recommendation: yes.
    **Answer (owner, 2026-12-24):** Yes.

6. **Storage & data.** A usage card with the media cache's total and its parts (photos, videos, stickers, other, as the
   core measures them) and the chats themselves shown apart and never cleared; Clear cache asks first and says files
   download again when opened. "Auto-download media": Photos, Audio, Videos and Documents, each Wi-Fi only, Wi-Fi and
   mobile data, or Never, starting from item 12's rules as they are now. "Fetch older history": the core's
   background fetch, off as today. Recommendation: yes.
    **Answer (owner, 2026-12-24):** Yes.

7. **Linked device.** The link's state, "ZapFast (Android)", and the primary phone and linked-since date only where the
   core knows them (the spec checks); the 14-day note; **Link again** (a fresh connection, nothing lost) and **Unlink**
   (asks keep or wipe, question 8). The latency of F-SET-12 ("Connected · 38 ms"): nothing in the core measures it.
   Leave it out and show "Connected"? Recommendation: leave it out.
    **Answer (owner, 2026-12-24):** Yes, leave the latency out; Linked device shows "Connected".

8. **Keep or wipe (TR-029, F-ONB-8).** Today the core wipes the archive on every logout. Make this item's one fork
   change so a logout leaves the archive alone and ZapFast asks: **Keep chats** (the default: the chats stay readable
   on this phone, with nothing sent or received, until linked again; linking the same number carries on with them,
   another number asks to wipe first) or **Wipe local data**. It applies to Unlink here and to the phone removing
   ZapFast, which shows DESIGN's full-screen "Device unlinked" with the same two choices, Link again and Export
   diagnostics, and fixes system review 08's problem 2. Recommendation: yes; nothing is wiped unattended any more.
    **Answer (owner, 2026-12-24):** Yes; a logout no longer wipes the archive, Keep chats is the default.

9. **The fork change.** One fork pull request with the logout change of question 8, Remove photo if question 2 keeps
   it, and anything else the spec finds missing, cut after the fork pull requests of earlier items. Recommendation:
   yes.
    **Answer (owner, 2026-12-24):** Yes.

10. **Network.** A proxy (F-SET-8, P1): HTTP, SOCKS5 or SOCKS5h with an optional user and password (the password kept
    encrypted on the phone); off by default; applied to everything the core sends and to item 19's GIF previews; a
    wrong address shows the core's own message ("Enter a proxy address like socks5://127.0.0.1:1080"); Linked device
    and About open the same screen (DESIGN §14). Recommendation: yes, in this item.
    **Answer (owner, 2026-12-24):** Yes, in this item.

11. **Previews for received links.** Spec 018 postponed, to this item, fetching a preview for a received link that came
    without one, because each fetch reaches the linked site from this phone. Keep only the previews senders attach, as
    now, and leave this out of item 28 as later work? Recommendation: leave it out; most links arrive with a preview.
    **Answer (owner, 2026-12-24):** Yes, leave it out; later work.

12. **Diagnostics.** A Diagnostics screen with the connection details (state, since when, reconnects, proxy on or
    off) and **Export diagnostics**: a zip of ZapFast's and the core's redacted logs, device and app information and
    the revisions, shared through the share sheet, never holding chats, numbers or keys (TRD §14), checked by a test.
    Recommendation: yes, in this item (F-SET-10, P1).
    **Answer (owner, 2026-12-24):** Yes, in this item.

13. **About.** "ZapFast", the version, build and ABI; chips with the core's commit and the WhatsApp library's revision;
    Export diagnostics, Proxy and Open-source licences (the Android and the Rust libraries, listed when the app is
    built); and the disclaimer card, worded as the PRD's unofficial-client note. Recommendation: yes.
    **Answer (owner, 2026-12-24):** Yes.

14. **Hands-on runs.** Recommendation: appearance, notification and storage settings freely (they are ZapFast's own;
    Clear cache only makes media download again); the name, About and photo only with your go-ahead in that run, set
    back at the end; Link again and Unlink only with your go-ahead in that session (CLAUDE.md), Keep chats first and
    Wipe only on a phone you name for it; a proxy only one you name for the run; the diagnostics bundle opened and read
    for numbers and text before it is shared, and shared only with you; the test contact's name and number never in
    the repository.
    **Answer (owner, 2026-12-24):** Yes.

## Revisions

- 2026-12-24: drafted.
- 2026-12-24: the owner answered all fourteen questions with the recommendations (PR 110); accepted.
