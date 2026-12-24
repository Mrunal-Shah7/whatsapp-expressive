# Spec: settings screens

**Status:** Draft
**EGM review:** not run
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

The Settings tab gets its search, the profile card and every row around item 23's Privacy and App lock. The owner
can edit their name, About and photo; pick Light, Dark or System with AMOLED black; set the doodle background, Enter
sends and auto-download; see and clear ZapFast's storage; check the background connection; open each notification
channel; edit the quick replies for declined calls; set a proxy; export a redacted diagnostics bundle; and read
About. Linked device shows the link with Relink and Unlink. **A logout never wipes the chats unasked any more:**
when the phone removes ZapFast, or the owner unlinks, ZapFast keeps the chats by default, shows "Device unlinked"
with Keep chats or Wipe local data, and lets the owner read the kept chats until they link again.

## Words used here

- **From [spec 019](../019-media-receive/spec.md#words-used-here):** the owner, the core, the fork, the bridge, the
  fake core, the primary phone, this device, the viewer.
- **The archive:** ZapFast's encrypted message database on this phone (chats, messages, contacts, drafts, stars,
  labels). **The media cache:** downloaded photos, videos, stickers and files the core keeps beside it. **Local
  data:** the archive, the media cache and the cached profile photos together.
- **A logout:** the link to the account ends. Either **the phone removes ZapFast** (Linked devices › Log out on the
  primary phone, or WhatsApp ending the link after the phone is offline for about 14 days), or **the owner unlinks**
  from Linked device here.
- **Unlinked with kept chats:** after a logout, the archive is still on this phone and nothing is linked.
- **A ZapFast setting:** one kept on this phone only (DataStore, TRD T-19), changing nothing on the account.
  **An account setting:** one WhatsApp holds (name, About, photo) or the phone decides (Keep chats archived).
- **A segmented group** and **a row:** DESIGN §15's segmented list, with 40 dp tonal circle icons.
- **Build-order items named here** ([build order](../../README.md#build-order)): 6 onboarding and linking (the Link
  screen), 10 composer (link previews), 12 media receive (auto-download), 16 message notifications, 17 chat list
  actions (Labels), 18 search and starred, 19 emoji, stickers and GIFs (the GIPHY key), 21 contacts (the "You"
  chat), 23 privacy and security, 25 voice calls, 27 chat export, 29 states and accessibility. **Step 3c** is
  overhaul step 3c (onboarding, change 027).

## Decisions taken from the intent

The owner said yes to all fourteen suggestions (2026-12-24, PR 110). Briefly:

1. The Settings tab as DESIGN's text has it, with search, the profile card and three groups; rows only for built
   screens.
2. Profile: name, About and photo, sent to WhatsApp; the number read-only; Remove photo if the library can (it can,
   below); the "You" chat's header and the chat list's own-avatar chip open it.
3. Appearance: three theme tiles and the AMOLED switch; doodle, Enter sends, Text size, Keep chats archived shown
   read-only, the GIPHY key row.
4. Notifications: the connection and battery card, previews, the four channel rows, which app announces.
5. Quick replies for declined calls, editable, with Reset.
6. Storage: usage, Clear cache, auto-download per kind, Fetch older history.
7. Linked device without the latency.
8. A logout keeps the archive; Keep chats (default) or Wipe local data; "Device unlinked".
9. One fork pull request.
10. A proxy for all of ZapFast's traffic.
11. No previews fetched for received links that came without one; later work.
12. Diagnostics with the redacted export.
13. About with versions, licences and the disclaimer.
14. Hands-on runs only as the owner allows (see "Hands-on checks").

## Slices

The plan may build these in any order after their dependencies; each leaves the app working.

- **Slice A, the tab and Profile:** the Settings list and its search, the profile card, Profile, the own-avatar chip
  and the "You" chat's header. Needs items 18 and 21; item 23's two rows when built.
- **Slice B, Chats & appearance:** theme, AMOLED, doodle, Enter sends, Text size, Keep chats archived, GIF search.
  Needs item 19 for the GIF row.
- **Slice C, Notifications:** the status card, previews, the channel rows, which app announces, Quick replies. Needs
  items 16 and 25.
- **Slice D, Storage & data:** usage, Clear cache, auto-download, Fetch older history. Needs item 12.
- **Slice E, Linked device and logout:** Linked device, Relink, Unlink, keep or wipe, "Device unlinked", reading kept
  chats, another number. Needs the fork change and step 3c's Link screen.
- **Slice F, Network:** the proxy.
- **Slice G, Diagnostics and About.**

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
  Messages may arrive late."** with **Allow**, which asks Android as item 6's card does (item 6's warning chip, intent
  007 question 2). Hidden when allowed.
- **Search:** the search button opens a search field over the list. It matches what a row says and a few words for
  it (theme, dark, AMOLED, wallpaper, font, enter, proxy, SOCKS, logs, cache, download, unlink, quick replies,
  ringtone, GIPHY, licences), across the sub-screens' rows too; each hit shows the row and where it is ("Chats &
  appearance") and opens that screen with the row briefly highlighted. Nothing matches: **"No settings found"**.
  Search never reaches messages or chats.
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
  item 13 opens it) and **Remove photo** (only when there is one). A chosen photo opens a crop screen with a circle
  over a square: pinch and drag, **Done** and **Cancel**; Done sends the square to WhatsApp and the hero shows it with
  progress; a refusal puts the old photo back with the core's message. Remove photo asks **"Remove your profile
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
  - **Enter key sends**, a switch, off by default: on, Enter on a hardware or on-screen keyboard sends; Shift+Enter
    (and the keyboard's own new-line key, where it has one) still adds a line.
  - **Text size**: opens Android's display and text size settings (`open_in_new`); ZapFast's text follows them.
  - **Keep chats archived**: the phone's setting, **On** or **Off**, with **"Change this on your phone."** and no
    switch (spec 032 question 4). Until the phone has said, it reads **"Follows your phone"**. This needs the fork
    change to report the phone's value.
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
    still there. On, item 16's full version (the phone's lock-screen rule and item 23's app lock rule still apply).
  - **Chats** and **Groups**: each opens Android's page for that channel (sound, vibration, pop-up, on or off).
- **"Calls"** (when item 25 is built): **Incoming calls** and **Missed calls**, each opening its channel's page
  (the ringtone is chosen there); **Quick replies**, opening the next screen.
- **"Which app announces"** (when items 16 or 25 are built and the official WhatsApp is on the phone): the same
  choice and buttons as items 16's and 25's one-time sheets, showing what is in effect now.
- **Footnote:** **"Muted chats stay silent. Change sounds and vibration in Android's settings."**
- **Quick replies:** the four texts from item 25 in a list; a tap edits one (up to 120 characters, not empty), Save
  and Cancel; **Reset** in the top bar asks "Put back the original replies?". "Write your own" stays last on the
  ringing screen and is not edited here. A ZapFast setting.

### Storage & data (slice D; F-SET-5)

- **The usage card:** the total of what ZapFast keeps (the media cache plus the archive), as "2.4 GB"; a segmented bar
  and legend with **Photos**, **Videos**, **Stickers**, **Other files** (the core's media cache count) and **Chats**
  (the archive's size); and **Clear cache** (tonal). While the core counts: a loading indicator in place of the
  numbers. Offline does not matter: it is all on this phone.
- **Clear cache:** asks **"Clear cached media?"** / **"Photos, videos, stickers and files will download again when you
  open them. Your chats and messages stay."** with **Clear** and **Cancel**. Afterwards the card counts again and a
  snackbar says **"Cleared <size>"**. The archive, drafts, stars and the GIF and sticker favorites are never touched.
- **"Auto-download media":** **Photos**, **Audio**, **Videos** and **Documents**, each with **Wi-Fi and mobile data**,
  **Wi-Fi only** or **Never** ("Wi-Fi" means any unmetered network, "mobile data" a metered one, as spec 019 counts
  them). They start from the rules as built: **Photos** (with GIFs) Wi-Fi and mobile data (spec 019); **Audio**:
  voice notes Wi-Fi and mobile data, audio files Wi-Fi only (spec 029), so its row reads "Voice notes: Wi-Fi and
  mobile data" until changed, and a change applies to both; **Videos** and **Documents** Wi-Fi only (spec 019). Item
  12's other rules stay: 64 MiB and over always waits for a tap;
  never on roaming or a restricted network; nothing starts for a chat that is not on screen; a running automatic
  download stops when the network no longer allows it. A ZapFast setting.
- **"Fetch older history":** a switch, off by default: on, the core fetches older messages in the background, a few
  at a time, while connected; **"Uses data and battery in the background."** A ZapFast setting, sent to the core at
  every start.

### Linked device (slice E; F-SET-7)

- **The status card** (DESIGN "LinkedDevice"): **"ZapFast (Android)"** (the name the phone's Linked devices list
  shows) and a chip with the state: **"Connected"**, **"Connecting…"**, **"Waiting for network"**, **"Device
  unlinked"**. No latency (intent question 7).
- **Rows:** **Primary phone**, the account's number; **Linked since**, the date this phone linked, which ZapFast
  records when a link completes (left out for a link made before this item is built); **Network**, "Off" or "Proxy
  on", opening Network.
- **The 14-day note:** **"WhatsApp unlinks this device if your phone is offline for about 14 days."**
- **Relink** (tonal): reconnects to WhatsApp with the same link, as when the connection drops; nothing is lost and
  nothing is asked. Disabled while connecting; "Reconnecting…" meanwhile.
- **Unlink** (outlined, `error`): opens **"Unlink this device?"** with the segmented radios **Keep chats** (default)
  / **Wipe local data** and the body **"ZapFast is removed from your phone's linked devices. Kept chats stay readable
  here until you link again."** (with Wipe: **"Your chats, messages and media on this phone are deleted. This can't
  be undone."**), **Unlink** (filled `error`) and **Cancel**. Unlink tells WhatsApp, then goes to "Device unlinked",
  or with Wipe, wipes and goes to item 6's Link screen.

### Device unlinked (slice E; F-ONB-8, TR-029)

- **When:** after any logout, the moment ZapFast hears of it, and on every start until the owner links again or
  wipes. It covers every screen, behind item 23's app lock when that is on.
- **Layout** (DESIGN "Unlinked"): the Cookie9 200 `errorContainer` shape with `link_off`; **"Device unlinked"**; the
  body **"This device is no longer linked to your WhatsApp account."**; the segmented radios **Keep chats** (default,
  or what Unlink chose) / **Wipe local data**; **Link again** (filled); **View chats** (text, only with Keep chats);
  **Export diagnostics** (text).
- **Link again** with Keep chats opens item 6's Link screen (step 3c's); with Wipe local data it asks **"Wipe chats on
  this phone?"** / **"Your chats, messages and media on this phone are deleted. This can't be undone."** with **Wipe
  and link** and **Cancel**, wipes, then opens the Link screen.
- **View chats:** the chat list with the kept chats, a banner **"This device is unlinked."** with **Link again**;
  chats open and read as before, search and starred work, downloaded media opens. Nothing can be sent, reacted to,
  deleted or changed: the composer is replaced by **"Link again to send messages."**, and actions that need WhatsApp
  are greyed out with that line. Media not yet downloaded reads "Not downloaded" and cannot be fetched. The Settings
  tab shows Linked device's "Device unlinked" state; account rows (Profile, Privacy) are read-only.
- **Linking the same number again** carries on with the kept chats: the phone's sync adds what arrived meanwhile.
- **Linking another number:** once the phone shows the new link and before anything is synced, ZapFast shows **"These
  chats belong to another number"** / **"Wipe them to use <new number>, or keep them and unlink."** with **Wipe and
  continue** and **Keep and unlink**. Wipe deletes local data and the new link syncs; Keep unlinks the new account
  and returns to "Device unlinked" with the old chats. Nothing of the two accounts is ever mixed.
- **Notifications:** at a logout, message notifications are withdrawn and the connection notification reads **"Device
  unlinked"** (system review 08 problem 2: the state stays until the owner acts, no longer replaced by
  "Connecting…" in the same pass). The connection service then runs only while ZapFast is on screen, as for any
  unlinked state (change 006). Launcher shortcuts (item 15) are kept with Keep chats and removed with Wipe.
- **Wipe local data** deletes the archive, the media cache and cached photos, drafts and outbox, the "Linked since"
  record and the GIF and sticker favorites kept with the account; ZapFast settings (theme, notifications, auto-download,
  proxy, GIPHY key, quick replies) stay. The archive key stays in the Keystore for the next archive (F-SEC-9 is
  unchanged).

### Network (slice F; F-SET-8)

- **One screen**, opened from the Network row, from Linked device's Network row and from About's Proxy row (DESIGN
  §14).
- **Use a proxy**, a switch, off by default. On shows **Proxy address** (for example `socks5://127.0.0.1:1080`;
  `http://`, `socks5://` and `socks5h://`, and a bare `host:port` means HTTP), **User name** and **Password**
  (optional), and **Save**.
- **Save** checks the address as the core reads it; a wrong one shows the core's message **"Enter a proxy address
  like socks5://127.0.0.1:1080"** under the field and saves nothing. Saved, the core uses it for everything it sends
  (the WhatsApp connection, media, link previews, GIF search and previews, sticker imports) and reconnects; the
  status line reads "Reconnecting through the proxy…" and then the connection's state. Switching off reconnects
  directly.
- **A proxy that does not answer:** the connection keeps trying as for any network failure, and the screen shows the
  core's reason (for example "The proxy cannot reach the host").
- **Kept:** the address and user name as a ZapFast setting; the password encrypted with the Keystore like the GIPHY
  key. Never logged, never in the diagnostics bundle (which says only "Proxy: on" or "off").

### Diagnostics (slice G; F-SET-10)

- **"Connection":** the state and since when, the reconnects in the last 24 hours, the proxy on or off, the
  background battery state, the core's commit and the WhatsApp library's revision.
- **Export diagnostics** (also on About and on "Device unlinked", and item 29's fatal page): builds a zip and opens the
  share sheet. The zip holds `zapfast.log` (ZapFast's last 5,000 log lines), `core.log` (the core's last 5,000 lines,
  already redacted as today), `device.txt` (Android version, model, ABI, ZapFast version and build, core commit,
  library revision, the connection details above) and nothing else. Never the archive or any database, message text,
  names, phone numbers, IDs, keys, the GIPHY key, the proxy address or its password, pairing codes or QR payloads.
  While building: a progress line; a failure says **"Couldn't build the diagnostics file."**
- **The logs:** ZapFast keeps both logs on this phone (TRD §12.4's ring buffer, `filesDir/logs/`), only as redacted
  lines; they are never sent anywhere except by this export.

### About (slice G; F-SET-11)

- **Layout** (DESIGN "About"): the Cookie9 110 bolt; **"ZapFast"**; **"Version <name> (<code>) · <ABI>"**; chips
  **"Core <short commit>"** and **"whatsapp-rust <short rev>"** (a tap copies the full one); a segmented group:
  **Export diagnostics**, **Proxy**, **Open-source licences**; the disclaimer card with the Welcome screen's words:
  **"Unofficial client"** / **"ZapFast links to your account as a companion device. Using an unofficial client may
  break WhatsApp's terms and could get your number suspended."**
- **Open-source licences:** a list of every library in the app, Android and Rust, each with its licence text,
  generated when the app is built, so it is never out of date.

### Accessibility

- Every row is one focusable item reading its title, subtitle and state ("AMOLED black, switch, off"); the theme tiles
  read "Light theme, selected"; the storage bar is described in words ("Photos 1.1 GB, Videos 800 MB…"); "Device
  unlinked" announces itself. Text scales to 200 % without cut words (item 29 audits it).

### Bridge (module 10)

- Exposes the core's `SetProfile`, `SetProfilePicture`, `SetHistoryPrefetch`, `Unlink`, `Relink`, `SetProxy`,
  `LoadStorageStats`, `ClearMediaCache`, the account's name and About in `Me`, `StorageStats`, and the fork's new
  commands and events (below), plus the core's proxy-address check. Not `SetKeepChatsArchived` (the phone decides,
  question 4 of spec 032) and not `StartOverArchive` (item 6's F-SEC-9, unchanged).
- Keeps the chats after a logout instead of dropping them (spec 015's "an unlinked account keeps nothing" is
  corrected for kept chats), and keeps the logout state until the owner acts.
- Keeps the core's redacted log lines for the export as well as writing them to Android's log.

### The fork change (module 10)

One pull request to the fork's `android-core`, cut after the fork pull requests of earlier items that are merged
when this item is built:

- **A logout keeps local data:** it still ends the session (the link's keys) but no longer clears the archive, the
  media cache, the cached photos or the account's number. A new **`WipeLocalData`** command clears them (what a logout
  clears today), refused while linked.
- **Another number:** when a new link's number differs from the archive's, the core reports it and holds the sync
  until `WipeLocalData` (then it syncs) or `Unlink` (then the old chats stay).
- **`RemoveProfilePicture`:** removes the owner's own photo (the WhatsApp library has it,
  `profile().remove_profile_picture()` at `719f294`).
- **The phone's Keep chats archived:** reported to the interface when it is known or changes.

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
- **Unlink while offline:** ZapFast ends the link on this phone (the core's own path without a connection) and says
  **"Your phone may still list ZapFast until it is online. Remove it there if it does."**
- **Unlink while a call or an export runs:** the call ends and the export stops first, as the core does today.
- **The phone removes ZapFast while ZapFast is in the background:** the next screen the owner sees is "Device
  unlinked"; nothing is wiped meanwhile.
- **A wipe that fails** (a file in use, a full disk): **"Couldn't wipe everything. Try again."**; Link again stays
  disabled until it succeeds, so two accounts never mix.
- **A proxy with a password but no user name:** Save says "Enter the user name too."
- **The diagnostics zip** is written to ZapFast's cache, shared through a content link that only the receiving app can
  read, and deleted when the share sheet closes or within an hour.
- **App lock (item 23):** Settings and its screens are behind it like every screen; "Device unlinked" too.
- **Locked chats (item 23):** not in Settings search; their media counts in storage without naming them.

## Alternatives considered

- **Keep the core's wipe on logout and only add a warning:** the history the owner cares about would still vanish
  unattended, which is TR-029's whole problem.
- **Keep chats but no reading until linked again:** the owner could not look something up while relinking is
  impossible (the phone lost or away), which is the moment kept chats matter most.
- **An editable "Keep chats archived" switch:** ZapFast would fight the phone's setting (spec 032 question 4).
- **Latency in the chip:** nothing in the core measures it; showing a guess would mislead (intent question 7).
- **Android's own crop screen:** Android has none that every phone ships; ZapFast's own keeps the result square.
- **A proxy for WhatsApp only:** media, previews and GIFs would still leave directly, which defeats a proxy.

## Risks and limits

- **Kept chats after the phone removes ZapFast on purpose** (a lost or stolen phone): the archive stays on this phone
  until the owner wipes it. App lock (item 23) and the archive's encryption protect it; "Device unlinked" offers Wipe
  first thing.
- **Another number's link held before sync:** if ZapFast is killed at that moment, the next start shows the same
  question again; nothing syncs until it is answered.
- **The diagnostics bundle** leaving the phone: redaction is tested (AC-24) and the owner sees the share sheet's
  target; the bundle holds only what is listed.
- **A wrong proxy** cuts ZapFast off WhatsApp: the status line says why and switching it off reconnects directly.
- **Profile changes are public** to contacts: hands-on runs set them back (below).

## Hands-on checks

On the owner's phones, in the owner's own Claude Code session, as the intent's question 14 says:

- **Freely:** theme, AMOLED, doodle, Enter sends, Text size, previews, the channel pages, quick replies,
  auto-download, Fetch older history, Clear cache, Diagnostics (the zip opened and read here for numbers and text,
  never shared outside), About and licences.
- **Only with the owner's go-ahead in that run, set back at the end:** name, About and photo.
- **Only with the owner's go-ahead in that session (CLAUDE.md):** Relink and Unlink, Keep chats first; Wipe only on a
  phone the owner names for it; linking another number only with a number the owner names.
- **Only a proxy the owner names for the run.**
- The test contact's name and number never in screenshots, logs or the repository.

## Acceptance criteria

| ID | When | Then | Checked by |
|---|---|---|---|
| AC-1 | Settings opens | title, search, profile card, three groups in DESIGN's order; rows of unbuilt screens absent | screenshot test (fake core) |
| AC-2 | Search for "dark", "proxy", "logs" | each finds its row with where it is; a tap opens that screen with the row highlighted; "xyz" shows "No settings found" | unit test (search index), UI test |
| AC-3 | The battery is restricted | the line under the card and Notifications' card show Allow; allowed, both are gone | unit test, UI test |
| AC-4 | Name saved, WhatsApp accepts | the core gets the name; the row and the card show it | unit test (fake core) |
| AC-5 | Name saved, WhatsApp refuses or offline | the old name returns with the core's message; nothing queued | unit test |
| AC-6 | A photo chosen and cropped | the core gets a square picture; a refusal puts the old one back | unit test, UI test |
| AC-7 | Remove photo, confirmed | the fork's command is sent; the hero shows initials | unit test; fork test |
| AC-8 | The chat list's avatar chip and the "You" header tapped | Settings and Profile open | UI test |
| AC-9 | Theme or AMOLED changed | every screen switches at once and the choice survives a restart | unit test (store), screenshot tests |
| AC-10 | Doodle off; Enter sends on | the conversation shows no doodle; Enter sends and Shift+Enter adds a line | UI tests |
| AC-11 | Keep chats archived | shows the phone's value with "Change this on your phone.", or "Follows your phone" before it is known | unit test (fork event) |
| AC-12 | Show previews off | message notifications carry only "ZapFast" / "New message" with Reply and Mark as read | unit test (item 16's builder) |
| AC-13 | A channel row tapped | Android's page for that channel opens | instrumented test |
| AC-14 | A quick reply edited, then Reset | the ringing screen shows the edit; Reset brings the four originals | unit test |
| AC-15 | Storage opens | the card shows the media cache's parts and the archive's size, and a total | unit test (fake core) |
| AC-16 | Clear cache confirmed | the core clears the media cache; the archive is untouched; "Cleared <size>" | unit test; fork test that the archive survives |
| AC-17 | Auto-download set to Never for Photos | no photo downloads by itself; a tap still downloads; 64 MiB and roaming rules hold | unit test (policy) |
| AC-18 | Fetch older history on | the core is told at every start | unit test |
| AC-19 | Linked device opens | name, state chip without latency, number, linked since (or none for an old link), the 14-day note | screenshot test |
| AC-20 | Relink | the core reconnects; nothing is lost | unit test |
| AC-21 | Unlink with Keep chats | the core logs out; the archive, media and number stay; "Device unlinked" shows | fork test; unit test |
| AC-22 | The phone removes ZapFast | the archive stays; "Device unlinked" shows now and after a restart; the connection notification reads "Device unlinked" and stays | fork test; unit test; system review 08 problem 2 closed |
| AC-23 | View chats while unlinked | chats read, search and starred work, nothing can be sent or changed | UI test |
| AC-24 | Diagnostics exported from sample logs holding numbers, IDs, names, keys and a proxy address | the zip holds only the three files; none of those appear | unit test (redaction suite) |
| AC-25 | Wipe local data | the archive, media, cached photos, drafts and the linked-since record are gone; ZapFast settings and the archive key stay | fork test; unit test |
| AC-26 | Another number links over kept chats | nothing syncs until Wipe and continue or Keep and unlink; the two never mix | fork test |
| AC-27 | A proxy saved | a wrong address shows the core's message; a right one reconnects through it; the password is stored encrypted and absent from logs and the zip | unit test; fork's proxy tests |
| AC-28 | About | version, ABI, both revisions, licences for Android and Rust libraries, the disclaimer | screenshot test; build check that the licence list is generated |
| AC-29 | TalkBack on every new screen | every row reads its title and state; the storage bar reads in words | accessibility test (item 29's checks) |

## Concerns

- **Spec 015's rule** ("an unlinked or logged-out account keeps nothing of its chats") is replaced for kept chats;
  system review 02 and the bridge's comment change with it. Who decides: the owner (decided in intent question 8).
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

## Revisions

- 2026-12-24: drafted.
- 2026-12-24: the owner said yes to all four questions (PR 117).
