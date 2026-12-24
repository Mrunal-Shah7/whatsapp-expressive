# Spec: settings screens

**Status:** Accepted (owner, 2026-12-24)
**EGM review:** spec 2026-12-24: 0 blocker, 40 major, 53 nit; 71 fixed, 3 contested, 1 escalated, 18 declined
**Triage:** [TR-072](../../triage.md) · **Intent:** [intent.md](intent.md) · **Written:** 2026-12-24
**From:** [PRD §9.17](../../../PRD.md#917-settings-set) F-SET-1, F-SET-3 to F-SET-5, F-SET-7 to F-SET-13;
[PRD §9.1](../../../PRD.md#91-onboarding-and-linking-onb) F-ONB-8; [PRD §11.7](../../../PRD.md#117-settings);
[TRD §5.3](../../../TRD.md#53-commandevent-coverage-ffi-surface), [§12.4](../../../TRD.md#124-log-redaction),
[§14](../../../TRD.md#14-logging-diagnostics-and-error-handling); [DESIGN](../../design/DESIGN.md) §11 "Settings",
"Profile", "Appearance", "Notifications", "Storage", "LinkedDevice", "About", "Unlinked", §14 ·
[build order](../../README.md#build-order) item 28
**Modules:** [09 Settings, privacy and security](../../system-review/09-settings-privacy-and-security.md),
[01 Onboarding and linking](../../system-review/01-onboarding-and-linking.md),
[08 Notifications and system integration](../../system-review/08-notifications-and-system.md),
[04 Media, voice and expressions](../../system-review/04-media-voice-and-expressions.md),
[02 Chat list and organization](../../system-review/02-chat-list-and-organization.md),
[03 Conversation and messaging](../../system-review/03-conversation-and-messaging.md),
[10 Platform](../../system-review/10-platform.md)

<!-- Status becomes: Accepted (owner, YYYY-MM-DD) | Superseded by change NNN.
     EGM review becomes the result line written by the egm-gate skill, or: skipped (role, YYYY-MM-DD): reason.
     It must be one of those two before the status is Accepted.
     Behaviour as a user or caller sees it. How to build it belongs in plan.md. -->

## Summary

The Settings tab gets its search, the profile card and every row around item 23's Privacy and App lock: Profile,
Chats & appearance, Notifications with quick replies, Storage & data, Linked device, Network (a proxy), Diagnostics
and About. A logout no longer wipes the chats unasked: ZapFast keeps them by default, shows "Device unlinked" with
Keep chats or Wipe local data, and lets the owner read the kept chats, without sending anything, until they link
again.

## Words used here

- **The core:** the Rust engine under the app, built from **the fork** (the owner's copy of ZapFast's
  `android-core`, at `f3e6f0b` here) and the WhatsApp library `whatsapp-rust` (revision `719f294`). **The bridge:**
  the layer that passes the app's commands to the core and the core's events back (module 10). **The fake core:** the
  bridge's test stand-in that plays the core's events, used by unit and screenshot tests. **The primary phone:** the
  owner's phone with WhatsApp, which ZapFast links to. **This device:** the Android phone ZapFast runs on.
- **The archive:** ZapFast's encrypted message database on this device (chats, messages, contacts, drafts, stars,
  labels), with its key in Android's Keystore. **The media cache:** downloaded photos, videos, stickers and files the
  core keeps beside it. **Local data:** the archive, the media cache and the cached profile photos together.
- **A logout:** the link to the account ends. Either **the phone removes ZapFast** (Linked devices › Log out on the
  primary phone, or WhatsApp ending the link after the phone is offline for about 14 days), or **the owner unlinks**
  from Linked device here.
- **Kept chats:** after a logout, the archive is still on this device and nothing is linked. The core reports this
  state every time it starts (see "The fork change").
- **Relink** (Linked device): reconnects with the link as it is, the core's `Reconnect`. **Link again** ("Device
  unlinked"): opens the Link screen to pair this device again.
- **A ZapFast setting:** one kept on this device only (DataStore, TRD T-19), changing nothing on the account.
  **An account setting:** one WhatsApp holds (name, About, photo) or the primary phone decides (Keep chats archived).
- **The connection notification:** the ongoing notification of the connection service, the background service that
  keeps ZapFast connected (change 006). **The `errors` channel:** change 006's channel for notices that need the
  owner.
- **A segmented group** and **a row:** DESIGN §15's segmented list, with 40 dp tonal circle icons. Cookie6 and Cookie9
  are DESIGN's shape tokens.
- **Build-order items named here** ([build order](../../README.md#build-order)): 6 onboarding and linking (the Link
  screen), 10 composer (link previews), 12 media receive (auto-download), 13 media send (the crop editor), 14 voice
  notes, 15 share sheet and links, 16 message notifications, 17 chat list actions (Labels), 18 search and starred, 19
  emoji, stickers and GIFs (the GIPHY key), 21 contacts (the "You" chat), 22 groups, 23 privacy and security, 25 voice
  calls, 27 chat export, 29 states and accessibility. **Step 3c** is the UI overhaul's onboarding step, change 027.
- **Earlier changes named here:** [006](../006-connection-service/spec.md), [007](../007-onboarding/intent.md),
  [015](../015-chat-list/spec.md), [018](../018-composer/spec.md), [019](../019-media-receive/spec.md),
  [024](../024-scheme-and-contrast/spec.md), [027](../027-expressive-onboarding/spec.md),
  [028](../028-media-send/spec.md), [029](../029-voice-notes/spec.md), [030](../030-share-and-links/spec.md),
  [031](../031-message-notifications/spec.md), [032](../032-chat-list-actions/spec.md),
  [033](../033-search-and-starred/spec.md), [034](../034-emoji-stickers-gifs/spec.md),
  [036](../036-contacts-and-new-chat/spec.md), [037](../037-groups/spec.md),
  [038](../038-privacy-and-security/spec.md), [040](../040-voice-calls/spec.md),
  [043](../043-chat-export/intent.md), [045](../045-states-accessibility-motion/intent.md).

## Decisions taken from the intent

The owner said yes to all fourteen suggestions (2026-12-24, PR 110). Briefly:

1. The Settings tab as DESIGN's text has it, with search, the profile card and three groups; rows only for built
   screens.
2. Profile: name, About and photo, sent to WhatsApp; the number read-only; Remove photo if the library can (it can,
   below); the "You" chat's header opens Profile and the chat list's own-avatar chip opens Settings.
3. Appearance: three theme tiles and the AMOLED switch; doodle, Enter sends and Text size; Keep chats archived shown
   read-only; the GIPHY key row.
4. Notifications: the connection and battery card, previews, the four channel rows, which app announces.
5. Quick replies for declined calls, editable, with Reset.
6. Storage: usage, Clear cache, auto-download per kind, Fetch older history.
7. Linked device without the latency (PRD F-SET-12: nothing in the core measures it).
8. A logout keeps the archive; Keep chats (default) or Wipe local data; "Device unlinked".
9. One fork pull request.
10. A proxy for all of ZapFast's traffic.
11. No previews fetched for received links that came without one; later work.
12. Diagnostics with the redacted export.
13. About with versions, licences and the disclaimer.
14. Hands-on runs only as the owner allows (see "Hands-on checks").

## Slices

Each slice leaves the app working once its dependencies are built. Slice E, with the fork change, fixes the data
loss of TR-029 and may be built first.

- **Slice A, the tab and Profile:** the Settings list and its search, the profile card, Profile, the own-avatar chip
  and the "You" chat's header. Needs items 18 and 21 for their rows; item 13 for the crop editor; the fork change for
  Remove photo (until then the sheet has no Remove photo).
- **Slice B, Chats & appearance:** theme, AMOLED, doodle, Enter sends, Text size, Keep chats archived, GIF search.
  Needs the fork change for Keep chats archived (until then the row is left out) and item 19 for the GIF row.
- **Slice C, Notifications:** the status card, previews, the message channel rows, Quick replies. Needs item 16;
  the Calls group and Quick replies need item 25.
- **Slice D, Storage & data:** usage, Clear cache, auto-download, Fetch older history. Needs item 12.
- **Slice E, Linked device and kept chats:** Linked device, Relink, Unlink, keep or wipe, "Device unlinked", View
  chats, another number. Needs the fork change and step 3c's Link screen. Its Network row comes with slice F and its
  Export diagnostics button with slice G.
- **Slice F, Network:** the proxy.
- **Slice G, Diagnostics and About.** About's Proxy row comes with slice F.

## What will change

### The Settings tab (slice A; F-SET-9, §11.7)

- **Layout** (DESIGN "Settings"): the large title **"Settings"** with a search button; the **profile card**; three
  segmented groups:
  - **Privacy** (item 23), **Chats & appearance**, **Notifications**;
  - **Storage & data**, **App lock** (item 23), **Linked device**, **Network**;
  - **Starred** (item 18's starred list), **Labels** (item 17's Labels screen), **Diagnostics**, **About**.
- **Subtitles:** Chats & appearance "Theme, wallpaper, text size"; Notifications "Messages and calls"; Storage & data
  "<size> used" (the usage card's total); Linked device the link state as the profile chip words it; Network "Off" or
  "Proxy on"; Starred and Labels none; Diagnostics "Logs and connection"; About "Version <version>". Item 23's rows
  keep item 23's subtitles.
- **A row whose screen is not built** when this item is built is left out (Privacy and App lock before item 23,
  Starred before item 18, Labels before item 17).
- **The profile card:** the owner's photo (item 21's avatar, Cookie6 72, initials when there is none), the name
  (`titleLarge`), the About on one line, and a chip with the connection's state in the connection notification's
  words ("Connected", "Connecting…", "Waiting for network", "Device unlinked"), a `tertiary` dot when connected. A
  tap opens Profile.
- **The battery line:** when Android restricts ZapFast's battery, a line under the card, **"Battery is restricted.
  Messages may arrive late."** with **Allow**, which opens Android's battery request as item 6's "Unrestricted
  battery" card does (the warning item 6 left to this item, intent 007 question 2). Hidden when allowed.
- **Search** (owner, 2026-12-24, spec question 3): the search button opens a search field over the list. One fixed
  list holds every row of Settings and its screens, each with its title and a few extra words (for Theme: dark,
  light, AMOLED, black; for Network: proxy, SOCKS; for Diagnostics: logs; for Storage: cache, download; for Linked
  device: unlink; for Notifications: ringtone, quick replies; for GIF search: GIPHY; for About: licences, version).
  Rows of unbuilt screens are left out of it. Each hit shows the row and where it is ("Chats & appearance") and opens
  that screen with the row highlighted for a second. Nothing matches: **"No settings found"**. Search never reaches
  messages or chats.
- **Elsewhere:** the chat list's search bar gets its trailing own-avatar chip (spec 033 question 6), which opens
  Settings; the "You" chat's header (spec 036 question 7) opens Profile.

### Profile (slice A; F-SET-1)

- **Layout** (DESIGN "Profile"): the photo hero (Cookie6 190) with the camera button; a segmented group with **Name**,
  **About** and **Phone**; under it **"Your name and photo are visible to your contacts and in groups. Who sees your
  About and photo is set in Privacy."** (the last sentence only when item 23's Privacy is built).
- **Name:** a tap opens a field with the name, Save and Cancel. Empty cannot be saved; WhatsApp's limit (25
  characters) is shown as a counter. Save sends it to WhatsApp; the row shows the new name at once with a small
  progress mark, and if WhatsApp refuses it goes back with the core's own message (for example "Connect to WhatsApp
  to change your profile.").
- **About:** the same, up to 139 characters, empty allowed (WhatsApp shows none).
- **Phone:** the account's number as the phone shows it (with the country code), not editable, with a Copy button.
- **The camera button** opens a sheet: **Choose photo** (Android's photo picker), **Take photo** (the camera, as
  item 13 opens it) and **Remove photo** (only when there is one). A chosen photo opens item 13's crop editor locked
  to a square, as item 22 uses it for a group photo (spec 037); Done sends a square JPEG of at most 640 pixels,
  encoded again from its pixels so no location or camera details go with it, and the hero shows it with progress; a
  refusal puts the old photo back with the core's message. Remove photo asks **"Remove your profile
  photo?"** with **Remove** and **Cancel**.
- **Offline:** Name, About and the camera button stay usable; Save says "Connect to WhatsApp to change your profile."
  as the core does, nothing is queued.
- What the phone changes (a new name or photo set there) shows here when the core reports it.

### Chats & appearance (slice B; F-SET-3, F-SET-13)

- **"Theme":** three tiles, **Light**, **Dark** and **System** (default), each drawing small bubbles in its scheme;
  the selected one has the 3 dp `primary` ring. Then **AMOLED black**, a switch (off by default) that applies whenever
  the theme is dark, System at night included. Under them: **"Colors follow your wallpaper."** Both are ZapFast
  settings and apply at once, with no restart, to every screen (change 024's AMOLED surfaces).
- **"Chats":**
  - **Doodle background**, a switch, on by default: off shows the plain background in the conversation.
  - **Enter key sends**, a switch, off by default: on, Enter sends, on a hardware or an on-screen keyboard; on a
    hardware keyboard Shift+Enter still adds a line. Off, Enter adds a line and the send button sends.
  - **Text size**: opens Android's display and text size settings (`open_in_new`); ZapFast's text follows them.
  - **Keep chats archived**: the phone's setting, **On** or **Off**, with **"Change this on your phone."** and no
    switch (spec 032 question 4). Until the core has reported the primary phone's value, it reads **"Follows your
    phone"**. The core reads that value but reports it nowhere today, so the fork change adds an event for it.
- **"GIF search"** (when item 19 is built): **GIPHY key**, "Added" or "Not added". A tap opens item 19's key sheet:
  **Change key** and **Remove key** with item 19's words (spec 034 question 16); they leave the GIFs tab's menu.

### Notifications (slice C; F-SET-4)

- **The status card** (DESIGN "Notifications"):
  - Connected or connecting with the battery allowed: **"Background connection is active"**.
  - Battery restricted: **"Android may pause ZapFast in the background"** with **Allow**.
  - Notifications off for ZapFast in Android: **"Notifications are off for ZapFast"** with **Turn on**, which opens
    Android's app notification settings.
  - Unlinked: **"Not linked"**.
- **"Messages":**
  - **Show previews**, a switch, on by default. Off, every message notification uses item 16's public version:
    **"ZapFast" / "New message"** (or **"<n> new messages"**), with no names, text or pictures, Reply and Mark as read
    still there. On, item 16's full version; this device's own lock-screen notification setting and item 23's app
    lock rule still apply.
  - **Chats** and **Groups**: each opens Android's page for that channel (sound, vibration, pop-up, on or off).
- **"Calls"** (when item 25 is built): **Incoming calls** and **Missed calls**, each opening its channel's page
  (the ringtone is chosen there); **Quick replies**, opening the next screen.
- **"Which app announces"** (when items 16 or 25 are built and the official WhatsApp is also on this device): the
  choice items 16 and 25 first ask in a one-time sheet, whether ZapFast or WhatsApp shows the notifications for
  messages and calls, with the same words and buttons, showing what is in effect now. A change applies at once.
- **Footnote:** **"Muted chats stay silent. Change sounds and vibration in Android's settings."**
- **Quick replies:** the four texts from item 25 in a list; a tap edits one (up to 120 characters, not empty), Save
  and Cancel; **Reset** in the top bar asks "Put back the original replies?". "Write your own" stays last on the
  ringing screen and is not edited here. A ZapFast setting.

### Storage & data (slice D; F-SET-5)

- **The usage card:** the total of what ZapFast keeps (the media cache plus the archive), as "2.4 GB"; a segmented bar
  and legend with **Photos**, **Videos**, **Stickers**, **Other files** (the core's media cache count) and **Chats**
  (the archive's file size, which the app measures, since the core's count covers the media cache only); and
  **Clear cache** (tonal). While the core counts: a loading indicator in place of the numbers. It works offline.
- **Clear cache:** asks **"Clear cached media?"** / **"Photos, videos, stickers and files will download again when you
  open them. Your chats and messages stay."** with **Clear** and **Cancel**. Afterwards the card counts again and a
  snackbar says **"Cleared <size>"**. The archive, drafts, stars and the GIF and sticker favorites are never touched.
- **"Auto-download media":** **Photos**, **Voice notes**, **Audio files**, **Videos** and **Documents**, each with
  **Wi-Fi and mobile data**, **Wi-Fi only** or **Never** ("Wi-Fi" means any unmetered network, "mobile data" a metered
  one, as spec 019 counts them). They start from the rules as built: Photos (with GIFs) and Voice notes Wi-Fi and
  mobile data, Audio files, Videos and Documents Wi-Fi only (specs 019 and 029). Item 12's other rules stay: 64 MiB
  and over always waits for a tap; nothing downloads by itself on roaming or under Android's Data Saver; nothing starts
  for a chat that is not on screen; a running automatic download stops when the network no longer allows it. A
  ZapFast setting.
- **"Fetch older history":** a switch, off by default: on, the core fetches older messages in the background, in
  small batches, while connected; **"Uses data and battery in the background."** A ZapFast setting, sent to the core at
  every start.

### Linked device (slice E; F-SET-7)

- **The status card** (DESIGN "LinkedDevice"): **"ZapFast (Android)"** (the name the primary phone's Linked devices
  list shows) and a chip with the state: **"Connected"**, **"Connecting…"**, **"Waiting for network"**, **"Device
  unlinked"**. No latency (intent question 7).
- **Rows:** **Primary phone**, the account's number; **Network**, "Off" or "Proxy on", opening Network. No "Linked
  since" row: the core does not know the date, and the intent's question 7 shows only what the core knows.
- **The 14-day note:** **"WhatsApp unlinks this device if your phone is offline for about 14 days."**
- **Relink** (tonal): sends the core's `Reconnect` (change 006), the same as when the connection drops and comes back;
  the link and the chats stay as they are and nothing is asked. Disabled while connecting; "Reconnecting…" meanwhile.
- **Unlink** (outlined, `error`): opens **"Unlink this device?"** with the segmented radios **Keep chats** (default)
  / **Wipe local data** and the body **"ZapFast is removed from your phone's linked devices. Kept chats stay readable
  here until you link again."** (with Wipe: **"Your chats, messages and media on this device are deleted. This can't
  be undone."**), **Unlink** (filled `error`) and **Cancel**. Unlink tells WhatsApp, then shows "Device unlinked";
  with Wipe it wipes and opens item 6's Link screen.

### Kept chats and "Device unlinked" (slice E; F-ONB-8, TR-029)

- **The state:** after any logout, the core keeps local data and reports **kept chats** (an archive, no link) to the
  app at once and again every time it starts, worked out from what is on disk. It starts no pairing until the app
  asks (Link again). The app holds one linked or unlinked state for every screen from that report; nothing else
  decides it.
- **When it shows:** "Device unlinked" opens over the app the moment kept chats are reported, at a logout or at a
  start, until the owner links again or wipes. Item 23's app lock, when on, still comes first.
- **Layout** (DESIGN "Unlinked"): the Cookie9 200 `errorContainer` shape with `link_off`; **"Device unlinked"**; the
  body **"This device is no longer linked to your WhatsApp account."**; the segmented radios **Keep chats** (default,
  or what Unlink chose) / **Wipe local data**; **Link again** (filled); **View chats** (text, only with Keep chats);
  **Export diagnostics** (text). The radios choose what Link again does; they delete nothing by themselves.
- **Link again** with Keep chats opens item 6's Link screen (step 3c's); with Wipe local data it asks **"Wipe chats on
  this device?"** / **"Your chats, messages and media on this device are deleted. This can't be undone."** with
  **Wipe and link** and **Cancel**, wipes, then opens the Link screen.
- **View chats** (owner, 2026-12-24, spec question 1): the chat list with the kept chats and a banner **"This device
  is unlinked."** with **Link again**. Chats open and read as before, search and starred work, downloaded media opens.
  Nothing is sent or changed: the core refuses every command that would reach WhatsApp while unlinked, with the
  bridge's existing "not linked" error; the composer shows **"Link again to send messages."** (a new `Unlinked` case
  of the composer's `Writable` rule, change 018); actions that need WhatsApp are disabled. Media not yet downloaded
  reads "Not downloaded". Profile and item 23's Privacy are read-only. **The lock** (owner, 2026-12-24, spec question
  5): each time View chats opens while unlinked, ZapFast asks for this device's screen lock with Android's own prompt
  (the one item 23's app lock uses), whether app lock is on or off; Cancel stays on "Device unlinked". A device with no
  screen lock opens View chats with **"Set a screen lock to keep these chats private."** above the list.
- **Messages waiting at the logout:** the core marks every message still in the outbox **"Not sent"** in its chat and
  empties the outbox, so nothing goes out by itself after a later link. Drafts stay.
- **Shares and links while unlinked:** the share sheet target (item 15) and chat links (`wa.me`) open the chat
  read-only with **"Link again to send messages."**; nothing is queued and no "Sent" shows. Launcher shortcuts stay
  with Keep chats and are removed by a wipe.
- **Linking the same number again** carries on with the kept chats; the primary phone's sync adds what arrived
  meanwhile, as far as the phone sends it (see "Risks and limits").
- **Linking another number:** when a new link's number is not the kept archive's, the core ends that new link at once,
  before anything syncs, and reports it. ZapFast shows **"These chats belong to another number"** / **"Wipe them,
  then link <new number> again."** with **Wipe and link** (it wipes and opens the Link screen) and **Keep them**
  (back to "Device unlinked"). The primary phone of the other number may list ZapFast briefly; the core has already
  logged it out.
- **Notifications:** at a logout, message notifications are withdrawn, and a notice **"Device unlinked"** / **"Open
  ZapFast to link again or wipe your chats."** goes on the `errors` channel and stays until the owner links again or
  wipes (system review 08 problem 2). The connection service then runs only while ZapFast is on screen, as for any
  unlinked state (change 006).
- **Wipe local data** first deletes the archive's key from the Keystore, so whatever a wipe interrupted cannot be
  read; then it deletes the archive, the media cache, cached photos, drafts and the GIF and sticker favorites kept
  with the account. A new archive gets a new key. ZapFast settings (theme, notifications, auto-download, proxy, GIPHY
  key, quick replies) stay.

### Network (slice F; F-SET-8)

- **One screen**, opened from the Network row, from Linked device's Network row and from About's Proxy row (DESIGN
  §14).
- **Use a proxy**, a switch, off by default. On shows **Proxy address** (for example `socks5://127.0.0.1:1080`;
  `http://`, `socks5://` and `socks5h://`, and a bare `host:port` means HTTP), **User name** and **Password**
  (optional), and **Save**.
- **Save** checks the address with the core's own parser; a wrong one shows its message **"Enter a proxy address like
  socks5://127.0.0.1:1080"** under the field and saves nothing. Saved, the core uses it for everything it fetches and
  reconnects; the status line reads "Reconnecting through the proxy…" and then the connection's state. Switching off
  reconnects directly. The app sends the saved proxy to the core at every start, before the first connection.
- **What goes through it** (checked in the fork at `f3e6f0b`): the WhatsApp connection (`worker.rs`, its transport
  factory), media, profile photos, GIF search and previews and sticker imports (`proxy::agent()`), link previews
  (`worker/link_preview.rs`, from the saved setting) and update checks. After item 19, the app itself fetches
  nothing.
- **A proxy that does not answer:** the connection keeps trying as for any network failure, and the screen shows the
  reason the core gives.
- **Kept:** the address and user name as a ZapFast setting; the password encrypted with the Keystore like the GIPHY
  key. ZapFast's logs never hold the address or the password, and the diagnostics export says only "Proxy: on" or
  "off".

### Diagnostics (slice G; F-SET-10)

- **"Connection":** the state and since when, the proxy on or off, the background battery state, the core's commit
  and the WhatsApp library's revision.
- **Export diagnostics** (also on About, on "Device unlinked", and on item 29's fatal page): builds a zip and opens the
  share sheet. The zip holds `zapfast.log` (the app's last 5,000 log lines), `core.log` (the core's last 5,000
  lines), the redacted crash reports TRD §14 keeps, if any, and `device.txt` (Android version, model, ABI, ZapFast
  version and build, core commit, library revision, the connection details above).
- **What is in the lines:** both logs are written through TRD §12.4's release filter in every build, the core's lines
  after the core's own redaction (its `scrubbed` and `protocol_summary`, `logging.rs` in the bridge). Lines are built
  from fields, not from message text or names; phone numbers, IDs, keys, the GIPHY key, the proxy address and
  password, pairing codes and QR payloads are removed by pattern. The archive and the databases are never in the zip.
- **The log files:** kept on this device in `filesDir/logs/` (the ring buffer TRD §12.4 plans, built here), sent
  nowhere except by this export. While the zip is built: a progress line; a failure says **"Couldn't build the
  diagnostics file."**

### About (slice G; F-SET-11)

- **Layout** (DESIGN "About"): the Cookie9 110 bolt; **"ZapFast"**; **"Version <name> (<code>) · <ABI>"**; chips
  **"Core <short commit>"** and **"whatsapp-rust <short rev>"** (a tap copies the full one); a segmented group:
  **Export diagnostics**, **Proxy**, **Open-source licences**; the disclaimer card with the Welcome screen's words:
  **"Unofficial client"** / **"ZapFast links to your account as a companion device. Using an unofficial client may
  break WhatsApp's terms and could get your number suspended."**
- **Open-source licences:** every Android and Rust library in the app, each with its licence text. The list is made
  from the build's dependencies each time the app is built (the plan picks the tools).

### Accessibility

- Every row is one focusable item reading its title, subtitle and state ("AMOLED black, switch, off"); the theme tiles
  read "Light theme, selected"; the storage bar is described in words ("Photos 1.1 GB, Videos 800 MB…"); "Device
  unlinked" is announced when it opens. Text scales to 200 % with no text cut off (item 29 audits it).

### Bridge (module 10)

- Exposes the core's `SetProfile`, `SetProfilePicture`, `SetHistoryPrefetch`, `Unlink`, `SetProxy`,
  `LoadStorageStats`, `ClearMediaCache`, the account's name and About in the core's `Me` event, its `StorageStats`
  event, the core's proxy-address check, and the fork's new commands and events (below). Relink uses the existing
  `Reconnect`. Not the core's `Relink` (a new client, for a spent pairing), not `SetKeepChatsArchived` (the primary
  phone decides, spec 032 question 4) and not `StartOverArchive` (item 6's F-SEC-9, unchanged).
- Keeps the chats after a logout instead of dropping them: the bridge's rule "An unlinked or logged-out account keeps
  nothing of its chats (spec 015)" (`RealCoreBridge.kt`, `onLink`) becomes "drops them only after a wipe".
- Keeps the core's redacted log lines in `core.log` for the export, as well as writing them to Android's log.

### The fork change (module 10)

One pull request to the fork's `android-core`, cut after the fork pull requests of earlier items that are merged
when this item is built:

- **A logout keeps local data:** it still ends the session (the link's keys) but no longer clears the archive, the
  media cache, the cached photos or the account's number. Messages in the outbox are marked not sent and the outbox
  is emptied.
- **Kept chats as a state:** at every start, with an archive and no session, the core reports kept chats, serves the
  archive for reading, refuses commands that would reach WhatsApp with its "not linked" error, and starts pairing
  only when asked.
- **`WipeLocalData`:** deletes local data and the archive's key, key first; refused while a link is active. It is
  new because `RemoveAccount` unlinks and removes a whole account folder (a desktop feature) and `StartOverArchive`
  is for an unreadable archive only.
- **Another number:** when a new link's number differs from the kept archive's, the core logs that link out before any
  sync and reports it.
- **`RemoveProfilePicture`:** removes the owner's own photo (the WhatsApp library has it,
  `profile().remove_profile_picture()` at `719f294`).
- **The primary phone's Keep chats archived:** the core reads it (`phone_unarchive_chats`) but reports it nowhere; an
  event reports it when known or changed.

## What will not change

- **Item 23's Privacy and App lock screens**, items 16's and 25's notification channels and their one-time sheets:
  only reached from here.
- **The background connection keeps running** while linked (F-NOT-1, D-12); no setting turns it off.
- **Colours:** the vivid scheme from the phone's wallpaper (D-16); no colour picker.
- **Keep chats archived** is not changed from ZapFast (spec 032 question 4).
- **Chat export's allow setting** is item 27's and follows app lock; it has no Settings row (intent 043 question 2).
- **Previews for received links** that came without one: none are fetched (intent question 11); spec 018 stands.
- **Two-step verification and other linked devices:** on the phone only.
- **"Archive key lost" (F-SEC-9)** and its start-over: as built in item 6.

## Rules and edge cases

- **Account settings while offline:** shown as last known; changes say "Connect to WhatsApp to change your
  profile."; nothing is queued, so a later reconnect never changes them unexpectedly.
- **Two changes at once:** a second Save on Name or About while the first is on its way waits for the first answer.
- **Long or unusual text:** names and About keep emoji and any script; the card cuts the About after one line with an
  ellipsis.
- **Theme change during a call or a recording:** applies without interrupting it.
- **Clear cache while a download runs:** that download is cancelled and its bubble reads "not downloaded".
- **Clear cache while a file is open in the viewer:** the viewer keeps showing it until it closes.
- **Auto-download changed while downloads run:** running ones carry on; the new rule applies to the next.
- **Unlink while offline:** the core's `Unlink` with no connection ends the link on this device only; ZapFast says
  **"Your phone may still list ZapFast until it is online. Remove it there if it does."**
- **Unlink while a call or a chat export runs:** the call ends and the export stops first.
- **The phone removes ZapFast while ZapFast is in the background:** the next screen the owner sees is "Device
  unlinked"; nothing is wiped meanwhile.
- **A wipe that fails** (a file in use, a full disk): **"Couldn't wipe everything. Try again."**; the archive's key is
  already gone, so what is left cannot be read; Link again stays disabled until the wipe succeeds.
- **A proxy with a password but no user name:** Save says "Enter the user name too."
- **The diagnostics zip** is written to `cacheDir/diagnostics/`, shared through the app's existing content link, and
  deleted after an hour or at the next start, whichever comes first.
- **App lock (item 23):** Settings and its screens are behind it like every screen; "Device unlinked" too.
- **Locked chats (item 23):** not in Settings search; their media counts in storage without naming them.

## Alternatives considered

- **Keep the core's wipe on logout and only add a warning:** the history would still vanish without the owner
  choosing, which is what TR-029 reports.
- **Keep chats but no reading until linked again:** the owner could not look anything up while relinking is not
  possible, for example with the primary phone away.
- **Hold a new number's sync until the owner chooses:** the held link would have to survive restarts and could lose
  the first history sync; ending the link and pairing again after the wipe is simpler.
- **An editable "Keep chats archived" switch:** ZapFast would fight the primary phone's setting (spec 032 question 4).
- **Latency in the chip:** nothing in the core measures it (intent question 7).
- **A crop screen of Profile's own:** item 13's crop editor locked to a square, as item 22 uses it, does the job.
- **A proxy for WhatsApp only:** media, previews and GIFs would still go out directly, not through the proxy.

## Risks and limits

- **Kept chats after the primary phone removes ZapFast on purpose** (this device lost or stolen): the archive stays on
  this device until someone wipes it. The archive is encrypted with a key in this device's Keystore, so it is as safe
  as the device's own lock; View chats asks for that lock while unlinked (question 5).
- **The same number linked again:** the primary phone's sync may not send everything that arrived while unlinked;
  such messages are missing until the primary phone sends them, as on any new link.
- **The diagnostics zip** leaves the device only to the app the owner picks in the share sheet; AC-24's redaction
  tests check the patterns named under Diagnostics.
- **A wrong proxy** cuts ZapFast off WhatsApp: the status line says why and switching it off reconnects directly.
- **Profile changes are public** to contacts: hands-on runs set them back (below).

## Hands-on checks

On the owner's phones, in the owner's own Claude Code session, as the intent's question 14 says:

- **Freely:** theme, AMOLED, doodle, Enter sends, Text size, previews, the channel pages, quick replies,
  auto-download, Fetch older history, Clear cache, Diagnostics (the zip opened and read in that session for numbers
  and text, never shared outside), About and licences.
- **Only with the owner's go-ahead in that run, set back at the end:** name, About and photo.
- **Only with the owner's go-ahead in that session (CLAUDE.md):** Relink and Unlink, Keep chats first; Wipe only on a
  phone the owner names for it; linking another number only with a number the owner names.
- **Only a proxy the owner names for the run.**
- The test contact's name and number never in screenshots, logs or the repository.

## Acceptance criteria

| ID | When | Then | Checked by |
|---|---|---|---|
| AC-1 | Settings opens | title, search, profile card, three groups in DESIGN's order; rows of unbuilt screens absent | screenshot test (fake core) |
| AC-2 | Search for "dark", "proxy", "logs", then "xyz" | each finds its row with where it is and a tap opens that screen; "xyz" shows "No settings found"; every row shown in Settings is found by its title | unit test (search list), UI test |
| AC-3 | Android restricts the battery | the line under the card and Notifications' card show Allow; once allowed, both are gone | unit test, UI test |
| AC-4 | Name saved, WhatsApp accepts | the core gets the name; the row and the card show it | unit test (fake core) |
| AC-5 | Name saved, WhatsApp refuses or offline | the old name returns with the core's message; nothing queued | unit test |
| AC-6 | A photo chosen and cropped | the core gets a square JPEG of at most 640 px with no location or camera details; a refusal puts the old one back | unit test, UI test |
| AC-7 | Remove photo, confirmed | the fork's command is sent; the hero shows initials | unit test; fork test |
| AC-8 | The chat list's avatar chip, then the "You" header, tapped | the chip opens Settings; the header opens Profile | UI test |
| AC-9 | Theme or AMOLED changed | every screen switches at once and the choice survives a restart | unit test (store), screenshot tests |
| AC-10 | Doodle off; Enter sends on | the conversation shows no doodle; Enter sends; Shift+Enter on a hardware keyboard adds a line | UI tests |
| AC-11 | The core reports the primary phone's Keep chats archived | the row shows On or Off with "Change this on your phone."; before any report it reads "Follows your phone" | unit test (fork event) |
| AC-12 | Show previews off | message notifications carry only "ZapFast" / "New message" with Reply and Mark as read | unit test (item 16's builder) |
| AC-13 | A channel row tapped | Android's page for that channel opens | instrumented test |
| AC-14 | A quick reply edited, then Reset | the ringing screen shows the edit; Reset brings the four originals | unit test |
| AC-15 | Storage opens | the card shows the media cache's parts, the archive's file size and their total | unit test (fake core) |
| AC-16 | Clear cache confirmed | the core clears the media cache; the archive is untouched; "Cleared <size>" | unit test; fork test that the archive survives |
| AC-17 | Auto-download set to Never for Photos | no photo downloads by itself; a tap still downloads; the 64 MiB and roaming rules hold | unit test (policy) |
| AC-18 | Fetch older history on, then the app restarts | the core is told before it connects | unit test |
| AC-19 | Linked device opens | name, state chip without latency, the number, Network, the 14-day note; no Linked since row | screenshot test |
| AC-20 | Relink pressed | the bridge sends `Reconnect`; the chat list and the link state are the same afterwards | unit test (fake core) |
| AC-21 | Unlink with Keep chats | the core logs out; the archive, media and number stay; "Device unlinked" shows | fork test; unit test |
| AC-22 | The primary phone removes ZapFast | the archive stays; "Device unlinked" shows, and again after a restart from the core's report; the `errors` notice stays until Link again or a wipe; message notifications are withdrawn | fork test; unit test |
| AC-23a | View chats pressed while unlinked | Android's screen-lock prompt shows first; Cancel stays on "Device unlinked"; with no screen lock set, the list opens with the screen-lock line | unit test; instrumented test |
| AC-23 | View chats while unlinked | chats read, search and starred work; the composer shows "Link again to send messages."; every send or change is refused by the core with "not linked" | UI test; fork test |
| AC-24 | Messages are in the outbox at a logout | they show "Not sent"; after the same number links again none is sent | fork test |
| AC-25 | A share or a chat link arrives while unlinked | the chat opens read-only; nothing is queued and no "Sent" shows | unit test |
| AC-26 | Wipe local data, confirmed | the key is deleted first, then the archive, media, cached photos and drafts; ZapFast settings stay; a wipe interrupted after the key leaves nothing readable | fork test; unit test |
| AC-27 | A wipe fails | "Couldn't wipe everything. Try again." shows and Link again stays disabled | unit test |
| AC-28 | `WipeLocalData` sent while a link is active | the core refuses it | fork test |
| AC-29 | Another number links over kept chats | the core logs that link out before any sync; "These chats belong to another number" shows; Keep them returns to "Device unlinked" with the old chats unchanged | fork test; unit test |
| AC-30 | Unlink while offline | the message about the primary phone still listing ZapFast shows | unit test |
| AC-31 | Diagnostics exported from sample logs holding numbers, IDs, keys, a GIPHY key and a proxy address and password | the zip holds only the listed files; none of those values appear | unit test (redaction suite) |
| AC-32 | The diagnostics zip is shared, then an hour passes or the app restarts | the file is gone | unit test |
| AC-33 | A proxy saved | a wrong address shows the core's message; a right one reconnects through it and is sent again before the first connection after a restart; the password is stored encrypted and absent from logs and the zip | unit test; fork's proxy tests |
| AC-34 | About opens | version, ABI, both revisions, the disclaimer; the licences list holds both Android and Rust libraries | screenshot test; build check of the generated list |
| AC-35 | TalkBack on every new screen | every row reads its title and state; the storage bar reads in words | accessibility test (item 29's checks) |

## Concerns

- **The bridge's rule** "An unlinked or logged-out account keeps nothing of its chats (spec 015)" is replaced for kept
  chats; system review 02 and that comment change with it. Who decides: the owner (decided in intent question 8).
- **TRD §12.3** says Kotlin's only network call is GIF previews; item 19 moved those to the core (spec 034), so after
  item 19 Kotlin makes none and the proxy needs nothing from Kotlin. The TRD line is the owner's to correct.
- **PRD F-SET-12** (latency) stays unbuilt; its VERIFY tag can be answered "no core support". The PRD wording is the
  owner's.

## Questions for the owner

1. **Reading kept chats.** DESIGN's "Device unlinked" has only Link again and Export diagnostics. Add **View chats**
   (with Keep chats), opening the chat list read-only with a "This device is unlinked." banner, as above?
   Recommendation: yes; it is what keeping them is for.
   **Answer (owner, 2026-12-24):** Yes.

2. **Link previews you type** (spec 018 question 6, accepted "until item 28"): the core's preview fetch names
   "ZapFast" to the linked site and runs on mobile data too. With the proxy now available, keep it as it is?
   Recommendation: keep it; a proxy hides where it comes from, and naming the app is honest.
   **Answer (owner, 2026-12-24):** Yes.

3. **Search keywords.** Match a few extra words for each row (as listed under "The Settings tab"), not only what the
   row says? Recommendation: yes.
   **Answer (owner, 2026-12-24):** Yes.

4. **EGM review.** Run the repository's EGM review on this spec before you accept it (installed for this session
   only)? Recommendation: yes.
   **Answer (owner, 2026-12-24):** Yes.

5. **A lock before View chats** (from the EGM review). Kept chats by default mean that when the primary phone
   removes ZapFast because this device was lost, the chats stay readable on it; with item 23's app lock off, whoever
   holds the device can open View chats. Ask for this device's screen lock (Android's own prompt, the one item 23's
   app lock uses) each time View chats opens while unlinked, whether app lock is on or off? Recommendation: yes; it
   costs one prompt and keeps a lost device's chats closed.
   **Answer (owner, 2026-12-24):** Yes.

## Revisions

- 2026-12-24: drafted.
- 2026-12-24: the owner said yes to all four questions (PR 117).
- 2026-12-24: EGM review; fixes proposed (kept chats as a core state, outbox and sends while unlinked, another
  number ends the new link, wipe deletes the key first, Relink uses `Reconnect`, no Linked since row, item 13's crop
  editor, proxy coverage checked, diagnostics lines and zip rule, five auto-download rows, slices and acceptance
  criteria); question 5 added.
- 2026-12-24: the owner accepted the review's fixes and said yes to question 5 (the lock before View chats).
- 2026-12-24: spec accepted by the owner (PR 117).
- 2026-12-24: the diagnostics zip moves to `cacheDir/diagnostics/`, because item 27's plan empties `cacheDir/export/` (owner, item 27's question 2); written with plan part 1 (PR 126).
