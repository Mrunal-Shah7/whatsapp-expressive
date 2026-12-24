# Spec: empty, loading, error and offline states; accessibility; motion polish

**Status:** Accepted (owner, 2026-12-24)
**EGM review:** spec 2026-12-24: 1 blocker, 19 major, 31 nit; 47 fixed, 0 contested, 3 escalated, 0 declined
**Triage:** [TR-073](../../triage.md) · **Intent:** [intent.md](intent.md) · **Written:** 2026-12-24
**From:** [PRD §10.5](../../../PRD.md#105-motion-and-haptics), [§10.6](../../../PRD.md#106-iconography),
[§10.8](../../../PRD.md#108-accessibility), [§10.9](../../../PRD.md#109-empty-loading-error-and-offline-states),
F-CHL-9, NFR-10, §14 item 4; [TRD §8.7](../../../TRD.md#87-motion-and-haptics-implementation),
[§8.8](../../../TRD.md#88-screenshot-baselines), [§14](../../../TRD.md#14-logging-diagnostics-and-error-handling);
[DESIGN](../../design/DESIGN.md) §3 (`tertiaryContainer`), §7 (motion and haptics, reduced motion), §8 (Banner,
Empty state), §10 (screen index), §11 "ChatsEmpty", §13, `screens/ChatsEmpty-*.png` ·
[build order](../../README.md#build-order) item 29
**Modules:** all ten; mostly [10 Platform](../../system-review/10-platform.md), then each screen's module

<!-- Status becomes: Accepted (owner, YYYY-MM-DD) | Superseded by change NNN.
     EGM review becomes the result line written by the egm-gate skill, or: skipped (role, YYYY-MM-DD): reason.
     It must be one of those two before the status is Accepted.
     Behaviour as a user or caller sees it. How to build it belongs in plan.md. -->

## Summary

Every list screen in ZapFast gets the same four states: an empty state, a loading skeleton, an inline error with
Try again, and the offline banner under the top app bar of the four tabs and the conversation. Two crashes within a
minute, or a core that cannot start, show a full-screen page with Restart and Export logs, in place of a crash loop
or a blank screen. Every screen with a screenshot test gets automatic accessibility checks and a 200 % font render;
the P0 journeys get a TalkBack walk; and every motion moment the PRD and DESIGN list is checked on the phone and
reviewed by the owner from recordings.

## Words used here

- **From [spec 019](../019-media-receive/spec.md#words-used-here):** the owner, the core (the Rust engine ZapFast
  runs on), the fork, the bridge, the fake core (the bridge's stand-in in tests), the primary phone, this device.
  **The local database** is the core's store of chats and messages on this device (spec 032's word).
- **From [spec 006](../006-connection-service/spec.md) (item 5):** the connection service, the connection
  notification and the connection words ("Waiting for network", "Connecting…", "Can't connect. Tap to open",
  "Logged out", "Not linked", where Not linked means no account is linked on this device yet). **The phone has no
  network** means the service's network monitor reports no usable network (`usableNetwork` is false). This is not
  the same as the subtitle's "Waiting for network": the subtitle ranks Connected and Can't connect above it, so the
  two can differ for a few seconds after the network drops.
- **A list screen** is a screen whose main content is a scrolling list of rows (chats, contacts, calls, channels,
  posts, messages found, starred messages, media tiles). **A non-list screen** is any other screen.
- **The four states** are the empty state, the loading skeleton, the inline error and the offline banner, as defined
  under [What will change](#what-will-change).
- **Loaded from the network** means a list whose rows come from WhatsApp's servers or another service at the moment
  it opens (GIF search, sticker packs, a channel's older posts, a person's About, search for a number), as opposed to
  rows read from the local database.
- **A crash** is the app's main process ending because of an uncaught error in the app, a core panic (which ends the
  process at once, because the library is built to abort on panic) or an app-not-responding kill, as Android's own
  record of the app's past exits lists them. **The fatal page** is the full-screen page shown in place of the app
  after two crashes within 60 seconds or a failed core start.
- **Reduced motion** is Android's "Remove animations" (animator duration scale 0), as DESIGN §7 uses it.
- **The sample host** is the debug app's process with made-up chats (CLAUDE.md "Commands", the motion recordings).
- **Intent question N** is a question in [the intent](intent.md#open-questions); **spec question N** is one in
  [this spec's questions](#questions-for-the-owner).
- **Item N** is a row of [the build order](../../README.md#build-order). Items named here: 7 chat list (spec 015),
  9 conversation (spec 016), 11 message actions (PR 69), 12 media viewer (spec 019), 13 media send (spec 028),
  14 voice notes (spec 029), 15 share and links (spec 030), 16 notifications (spec 031), 17 chat-list actions (spec
  032), 18 search and starred (spec 033), 19 emoji, stickers and GIFs (spec 034), 20 polls and rich messages (spec
  035), 21 contacts (spec 036), 22 groups (change 037), 23 privacy (change 038), 24 Updates (spec 039), 25 voice
  calls (spec 040), 26 video calls, 27 chat export, 28 settings, 30 hardening. **The overhaul** is change 020 and its
  steps (3a change 025, 3b change 026, 3c change 027).

## Decisions taken from the intent

All twelve intent questions were answered yes (owner, 2026-12-24, PR 107):

- One change; the plan in two parts. Part 1: the shared state components, crash handling and the fatal page, the
  automatic accessibility checks and the rule against stray animation timings. Part 2: the pass over every screen,
  the TalkBack walk and the motion review, once items 17 to 28 are built (intent question 1).
- Every list screen gets the four states; non-list screens only the states that fit (question 2).
- The offline banner shows on the four top-level tabs and in the conversation, after 2 seconds with no network, in
  the mock's words; the chat list's subtitle stays beside it (question 3).
- No banner while the phone has network but WhatsApp is still connecting, syncing or unreachable (question 4).
- The loading skeleton shows only after about 300 ms, with a slow shimmer that stops under reduced motion; the
  pull-to-refresh indicator stays (question 5).
- The inline error is only for lists loaded from the network; lists read from the local database have none
  (question 6).
- A crash writes a redacted crash file; two crashes within 60 seconds show the fatal page with Restart and Export
  logs (question 7).
- One shape-cluster empty state, a different icon and words per screen, no new mocks (question 8).
- Spec questions 1 to 7 were also answered yes (owner, 2026-12-24); questions 8 to 10 came from the EGM review.
- Accessibility: automatic checks in the screen tests plus a TalkBack walk of the P0 journeys on the sample host
  (question 9).
- Every screen, sheet and dialog rendered in Dark at 2.0× font; AMOLED only for the top-level screens and the
  conversation (question 10).
- Every swipe also works from a menu or button and appears in TalkBack's actions; chat rows get Archive, Mark read,
  Pin and Mute actions (question 11).
- Motion: a lint rule, a checklist of every moment, phone recordings for the owner; only what the owner names is
  changed (question 12).

## What will change

### 1. The empty state

- **Look:** the design system's `EmptyState` as it is (spec 005, DESIGN §8): the shape cluster of the ChatsEmpty
  mock (a large soft-burst shape in `primaryContainer` holding the screen's icon, a small `tertiaryContainer`
  cookie and a `primaryContainer` pill, placed as in the mock), a `titleLarge` title, a `bodyMedium` line and, where
  the screen has one thing to offer, one tonal button. Centred in the list's area, scrolling with it so pull to
  refresh still works where the screen has it. The cluster is decorative: TalkBack reads the title and the line,
  never the shapes or the icon.
- **Motion:** the cluster fades in at the default effects speed the first time it shows on a screen; it does not
  rotate or breathe (it is not a hero). Under reduced motion it appears at once.
- **Words:** each item's own words where its spec set them; this spec sets words only for the screens that have none
  (the table in [section 5](#5-which-screen-gets-which-state)). A title is at most four words; the line says what
  would fill the list.
- **Where a screen already has one** (the chat list's "No chats yet" from item 7, item 17's "All caught up" with
  "Show all chats", item 21's "No contacts on WhatsApp yet", item 24's Updates empty state): its words, icon and
  button stay; only the look is brought to this one component where it differs.

### 2. The loading skeleton

- **When:** a list screen whose rows are not there yet shows nothing for its first 300 ms; if the rows still have not
  come, the skeleton shows until they do, but only while the core is starting or running. When the core is stopped,
  has failed or is logged out, the list area stays blank and the subtitle, or the screen that owns that state
  (onboarding, item 28's relink, TRD §12.2's "Archive key lost" screen), says why. Rows that come within 300 ms appear with no skeleton at all. Once rows have
  shown, the skeleton never comes back on that screen while it stays open (a reload or a refresh keeps the rows on
  screen and uses the screen's own indicator, such as pull to refresh).
- **Look:** placeholder rows in the list's own shape, as many as fill the visible area: for chat, contact, call and
  channel rows a 52 dp circle and two bars (60 % and 40 % of the text width, the height of the row's two text
  lines); for media grids square tiles; for the conversation alternating left and right bubble shapes of three
  widths. Bars and shapes are `surfaceContainerHighest`; the row heights and paddings are the real rows', so nothing
  jumps when rows replace them. Plan part 1 adds a Skeleton row with these sizes to DESIGN §8.
- **Shimmer:** a soft band of `surfaceBright` at low alpha that sweeps across all placeholders together, once every
  1.6 seconds (an infinite decorative loop, the one kind DESIGN §7 allows a fixed timing for). Under reduced motion
  there is no shimmer: the placeholders are still.
- **Change to rows:** the rows fade in over the skeleton at the default effects speed; under reduced motion they
  replace it at once.
- **TalkBack:** the skeleton is one node that reads "Loading" (the screen's title is read before it as today);
  placeholders are not focusable.
- **Where it replaces a centred loading indicator** (today the chat list's first load): the indicator goes; the
  pull-to-refresh loading indicator for syncing (PRD §10.5) stays as it is.

### 3. The inline error

- **When:** a list loaded from the network that fails to load. Lists read from the local database have no error state
  (intent question 6): when the core cannot serve them, section 2's rule applies (no skeleton; the subtitle or the
  owning screen says why), and a core that fails to start shows the fatal page
  ([section 6](#6-crashes-and-the-fatal-page)).
- **Look:** in place of the list when nothing has loaded, or as the list's last row when more rows failed to load
  (a channel's older posts, more search results): an `error`-coloured `error_outline` icon, the screen's line, and a
  **Try again** button: a tonal button in place of the list, a text button as the last row. Touch target 48 dp.
- **Words:** each item's own where its spec set them (item 19's GIF failures, item 18's "Couldn't search. Try
  again.", item 20's "Couldn't load earlier votes. Tap to try again.", item 21's "Couldn't check this number. Try
  again."). Where none is set: **"Couldn't load. Try again."** with the button **Try again**.
- **Try again** loads again once per press; while it loads, the button is replaced by a small contained loading
  indicator, and a second press does nothing. A failure again shows the same error; there is no automatic retry
  loop, except where an item's spec already loads again by itself once the connection is back (item 19's GIF tab).
- **Offline:** a list loaded from the network that cannot load because the phone has no network (the same 2-second
  held signal as the banner, section 4) shows the item's own offline line where its spec set one, otherwise
  **"You're offline. This loads when you're back online."** with no button, and loads by itself once the phone has
  network again.
- **TalkBack:** the line is read when the error appears (a polite announcement); the button reads "Try again".

### 4. The offline banner

- **Where:** under the top app bar of the four top-level tabs (Chats, Updates, Calls, Settings) and of the
  conversation, above the list, as the ChatsEmpty mock places it (on Chats, between the title area with its subtitle
  and the search bar). It is not on sub-screens, sheets, dialogs, the viewer, the call screens or onboarding.
- **When:** the network monitor has reported no usable network for 2 seconds without a break (intent question 3).
  It stays while there is none and slides out as soon as there is one, even before WhatsApp is reached again; the
  subtitle carries on from there ("Connecting…"). If the network comes back within the 2 seconds, nothing shows.
  The banner uses the network monitor's signal, not the subtitle's status, so the subtitle's own order (items 5 and
  7) stays as it is.
- **Not when** (intent question 4): the phone has network but the connection says "Connecting…", "Can't connect",
  "Logged out" or "Not linked", or a sync is running. Those stay in the chat list's subtitle and the connection
  notification as items 5 and 7 built them. "Logged out" and "Not linked" lead to onboarding and item 28's relink.
- **Look:** the design system's `ConnectionBanner` (spec 005): `tertiaryContainer`, radius 16, the `cloud_off` icon,
  `bodyMedium` text over up to three lines (it wraps; at 200 % font it grows, never clips), full width inside the
  screen's 16 dp margins. It slides in from under the app bar and the list moves down with it, at the default spatial
  speed; it slides out the same way. Under reduced motion it appears and goes at once.
- **Words:**
  - Chats and the conversation: **"You're offline. Messages you send will go out when you reconnect."** (the mock's
    words; they rest on the core's send queue, which TRD §14 marks [VERIFY@M2]).
  - Updates: **"You're offline. New updates arrive when you reconnect."**
  - Calls: **"You're offline. You can't make or get calls until you reconnect."**
  - Settings: **"You're offline. Some settings can't change until you reconnect."** (spec question 8; settings that
    need WhatsApp are greyed out offline, not queued, as spec 038 does).
- **Touch:** the banner takes no tap and has no close button; it is information only.
- **TalkBack:** when it appears, TalkBack announces its text once (polite); it is a single focusable node in reading
  order after the title. Its going is not announced.
- **The chat list's subtitle** shows what the connection status says, as today. Usually that is "Waiting for
  network…" beside the banner, as the mock shows; for a few seconds after a drop it can still say something else.

### 5. Which screen gets which state

Empty (E), loading skeleton (L), inline error or offline line (R) and offline banner (O, the banner only). "Own"
means the item's spec already sets the words, which stay. Words given here are for screens with none. Screens not
listed get none of the four (sheets with a fixed set of choices, settings pages, onboarding, the call screens, the
viewer, MessageInfo, whose lists are local receipts, and the composer's panels other than stickers and GIFs).

| Screen (DESIGN §10) | Item | E | L | R | O | Empty words where none are set |
|---|---|---|---|---|---|---|
| Chats | 7, 17 | own ("No chats yet"; filters "All caught up") | yes | — | yes | — |
| Archived | 17 | own ("No archived chats") | yes | — | — | — |
| LockedChats | 23 | yes | yes | — | — | **"No locked chats"** · "Chats you lock appear here." |
| ChatsSearch, ChatSearch | 18 | own ("No results for …") | yes | own | — | — |
| Starred | 18 | yes | yes | — | — | **"No starred messages"** · "Tap and hold a message, then the star, to find it here later." |
| NewChat, Forward | 21, 11 | own (21); Forward: own or below | yes | own (number check) | — | Forward: **"No chats yet"** · "Chats from your phone appear here as they sync." |
| Conv, ConvGroup | 9 | — (an empty chat shows its encryption notice as today) | yes | own (history from the phone, spec 016) | yes | — |
| MediaDocs | 21 | yes | yes | — | — | **"No media yet"** · "Photos, videos, links and documents in this chat appear here." (per tab: "No links yet", "No documents yet") |
| GroupInfo members, NewGroupMembers | 22 | own or below | yes | — | — | **"No contacts to add"** · "People you save on your phone appear here." |
| Blocked contacts (Privacy) | 23 | yes | yes | — | — | **"No blocked contacts"** · "People you block can't call you or send you messages." |
| Updates, Channel | 24 | own | yes | own (older posts) | yes (Updates) | — |
| Calls | 25 | own or below | yes | — | yes | **"No calls yet"** · "Calls you make and get on WhatsApp appear here." (Missed: **"No missed calls"**) |
| StickerPanel, GifPanel | 19 | own | yes | own (failure and offline lines) | — | — |
| ContactInfo | 21 | — | — | yes (the About line) | — | — |
| ShareTarget | 15 | own or below | yes | — | — | Forward's words |
| Labels | 17 | own or below | yes | — | — | **"No labels yet"** · "Labels you make help you sort your chats." |
| Settings | 28 | — | — | — | yes | — |

"Own or below" means: the item's spec sets its words if it has them; otherwise the words in the last column. Plan
part 2 reads each built screen and its spec, and records in `build.md` which words it found.

### 6. Crashes and the fatal page

- **Counting crashes:** each time the main process starts, before the connection service starts the core, ZapFast
  reads Android's record of its past exits and takes the main process's crashes, native crashes and
  app-not-responding kills (spec question 10). If the two newest of them since the stored "cleared at" time came
  within 60 seconds of each other, the core is not started and the fatal page shows. Nothing is written when the
  process dies, so a full disk or a core abort cannot hide a crash. The sample host's process (`:sample`) is left
  out by its name.
- **It holds until cleared:** the page keeps showing on every open until **Restart** or an app update sets "cleared
  at" to now (a new version may fix the crash). After that, one more crash alone does not bring the page back; two
  within 60 seconds do.
- **Crash file:** for the logs, the app's handler for uncaught errors writes a crash file in ZapFast's own storage:
  the time, the app and core versions, the thread, the error's type and its stack frames, and no error messages, so
  it holds no message text, numbers, JIDs, keys or pairing payloads (PRD F-SEC-8). A small new panic hook in the
  bridge writes the core's panic message to the log through the bridge's existing scrubbing before the process
  ends. The newest five crash files are kept (spec question 5).
- **A core that cannot start:** when the bridge's start call fails, the fatal page shows too (spec question 1). A
  stop that misses its deadline, which today reports the same failed state, does not show it; the plan tells the
  two apart. A connection failure after the core started stays "Can't connect" as today. Each open tries to start
  again, so no state is stored for this case. It applies during onboarding as well.
- **The notification:** while the page holds, the connection service posts its notification as **"ZapFast stopped.
  Open to restart."** (the intent's words; silent, on the connection channel, change 006) and does not stay running.
  Nothing is received from WhatsApp until Restart.
- **The fatal page:** full screen, in place of whatever screen was showing, on the app's background. It reads no core
  or feature-module state. A static hero shape (the soft burst in `errorContainer`, with the `error_outline` icon in
  `onErrorContainer`; no rotation), the title **"ZapFast stopped working"** (`headlineSmall`), the line **"ZapFast
  stopped more than once or couldn't start. Restart to try again."** (`bodyLarge`, spec question 8), and two buttons
  in a column: **Restart** (filled) and **Export logs** (tonal). Back leaves ZapFast (goes home); the page shows
  again on the next open, until Restart.
- **Restart** sets "cleared at", starts the core through the connection service and shows a loading indicator in the
  button until the core reports it is running; then the app opens where it would on a fresh start. If the start
  fails, the page stays.
- **Export logs** opens Android's share sheet with item 28's diagnostics zip (F-SET-10). Until item 28 is built, it
  shares a zip of the crash files only, never a database (spec question 9).
- **Not shown when** the core is stopped on purpose (Unlink, Logged out, Not linked): those keep their own screens
  (onboarding, item 28's relink).

### 7. Accessibility

- **TalkBack, every screen:**
  - Each screen's title is a heading; top-level tabs announce their name and selected state; the nav bar's badges
    and dots are read with the tab ("Chats, 3 unread", "Calls, 2 missed", "Updates, new updates").
  - Each list row is one focusable node that reads its parts in visual order (for a chat row: name, last message
    preview with its sender in groups, time, unread count, muted and pinned states), with the row's long-press as a
    TalkBack action.
  - Each bubble reads sender (in groups), the content summary (text, or "Photo", "Video, 0:42", "Voice message,
    0:12", "Sticker", "Poll: …", "Location", "Contact: …", plus its caption), time and status ("sent", "delivered",
    "read", "failed"), and "edited" or "forwarded" where shown (PRD §10.8). Its TalkBack actions are Reply, React,
    Forward, Copy, Star, Delete and Info where item 11 offers them, plus Open link where it has one.
  - Every icon button has a label; decorative icons and shapes are hidden from TalkBack.
  - State changes that appear on their own (the offline banner, an inline error, a snackbar, a send that failed)
    are announced once; list updates are not.
- **No gesture-only actions** (intent question 11): every swipe and drag has another way, and is in TalkBack's
  actions:
  - Swipe to reply (item 9): Reply in the bubble's actions and item 11's selection toolbar.
  - Chat list swipes (item 17): the row's TalkBack actions **Archive** (or **Unarchive**), **Mark as read** (or
    **Mark as unread**), **Pin** (or **Unpin**) and **Mute** (or **Unmute**), as the selection toolbar offers them.
  - Pull to refresh (Chats, Updates, Calls): a **Refresh** action on the list for TalkBack (spec question 3).
  - Swipe down to close the viewer (item 12) and to dismiss sheets: the close button and Back.
  - The voice-note mini player's swipe away (item 14): its close button.
  - Hold to record and slide to cancel or lock (item 14): item 14's spec already gives the tap-to-record way; the
    audit checks it works with TalkBack.
  - Drag to reorder (poll options, item 20; sticker packs, item 19): Move up and Move down actions.
- **Touch targets:** at least 48 × 48 dp for everything that takes a tap (PRD §10.6, §10.8), including chips, the
  reaction pills and the date pills where they take a tap.
- **Contrast:** text meets WCAG AA (4.5:1, 3:1 for large text) on its background in light, dark and AMOLED, at the
  phone's standard and raised contrast; icons that carry meaning meet 3:1. The doodle never lowers bubble-text
  contrast (PRD §10.8): measured with the doodle on.
- **Font scale:** at 200 % nothing clips or overlaps; text wraps, rows grow, and one-line places (the floating
  ongoing card, chips) ellipsize as DESIGN says. Bubbles reflow.
- **Reduced motion:** every screen behaves as DESIGN §7 says under reduced motion (checked in section 9).
- **Automatic checks** (intent question 9): every screen's tests run Android's accessibility checks (touch target
  size, text contrast, missing labels, duplicate clickable areas), and a finding fails the test. A known exception is
  written next to the test with its reason (for example, a decorative image that the check cannot tell is
  decorative). That these checks run in the Robolectric screen tests is an assumption plan part 1 verifies on one
  screen first; if contrast cannot be measured there, contrast is checked from the colour tokens as `ContrastTest`
  does today.
- **The TalkBack walk** (intent question 9): on the OnePlus, on the sample host, with TalkBack on, by swiping only (no
  touch exploration), these journeys, each there and back: open a chat from the list; read the last ten messages;
  reply to a message; react; forward; delete for me; send a photo; record and send a voice note; play one; open and
  close the viewer; search chats; open starred; archive and unarchive a chat; open the Updates tab and a channel;
  open the Calls tab; place and end a call to a sample contact (the sample host's fake core; nothing reaches
  WhatsApp); open Settings and change the theme; open a notification's Reply (on a sample notification). Each
  problem found is written in `build.md` with its fix, or with the item it is left to.

### 8. Screenshot renders

- Every screen's screenshot test adds the **Dark at 2.0× font** render (the harness's `DarkLargeFont`), for every
  screen, sheet and dialog that has a screenshot test (intent question 10).
- **AMOLED** renders for the four top-level tabs and the conversation (Chats and the conversation have them today).
- The shared state components (skeleton with the shimmer stopped at a fixed point, inline error, offline line,
  banner) are rendered once each in `core:designsystem`, in Dark, Light and Dark at 2.0×. Each list screen adds only
  its empty state, in Dark and Light, because its words and icon differ.
- The fatal page gets Dark, Light and Dark at 2.0× renders.
- New images are reviewed in the pull request as today (D-26). These renders have no reference PNG beyond ChatsEmpty
  and must simply not clip or overlap (DESIGN §13).

### 9. Motion

- **The rule** (intent question 12): a text check in the build, made like the existing `expressiveOptInCheck`, fails
  on a fixed animation timing (`tween`, `keyframes`, a fixed `durationMillis`) in any module's main sources outside
  `core:designsystem`, where the reduced-motion fallbacks and the infinite decorative loops live (DESIGN §7: the
  soft burst's rotation, breathing, the loading indicators, the typing dots, and this spec's shimmer). `snap()` is
  not a timing and is allowed. It passes on `main` today. Plan part 1 adds a one-line list of the allowed loops to
  DESIGN §7 and TRD §8.7.
- **The checklist:** every row of DESIGN §7's "Required animations" and "Haptics" tables, and every motion moment in
  PRD §10.5, is a row in `build.md`, with where it happens, whether it was seen on the phone (yes, or the item it is
  left to) and whether its reduced-motion form was seen.
- **Reduced motion, every screen:** with "Remove animations" on, each screen in the checklist is opened, scrolled and
  used once: no morphs, no rotation or breathing, screens, rows, cards, the banner and the skeleton change at once.
- **Recordings:** with `scripts/motion-phone.ps1` on the sample host, these journeys, with "Remove animations" off
  and on: the chat list to a chat and back (the shared avatar); send a message (the bubble and the mic↔send morph);
  react (the pill pop); swipe to reply; open and close a photo in the viewer (the shared media); switch the four
  tabs; open a sub-screen and go back with predictive back; pull to refresh; the offline banner in and out; the
  skeleton to rows; the FAB menu; a voice note's play and pause morph; the in-call screen's breathing. The owner
  watches them and names what feels off; only what the owner names is changed, each change written in `build.md`.
  No new motion moments are added (intent question 12).
- **Not this item:** frame drops and stutter from slowness or an app not yet compiled after install (TR-064) are
  item 30's (NFR-2, the Baseline Profile). This item fixes motion that is missing, wrong, or ignores reduced motion.

## What will not change

- **What any screen does:** no feature is added or removed. A gap that needs a feature goes to the triage log.
- **Each item's own words** for its empty, error and offline lines where its spec set them.
- **The connection subtitle and the connection notification** (items 5 and 7) for every state except the crash
  loop's "ZapFast stopped working. Tap to open."
- **Sends while offline:** they still wait in the core's queue and go out on reconnect (TRD §14); the banner only
  says so.
- **Pull to refresh** and its loading indicator for syncing.
- **No fork change** and no new bridge command or event. One small bridge change: the panic hook (section 6), which
  needs a Rust rebuild. The banner uses the network state the service already has; the crash count comes from
  Android's exit records.
- **The layering rules** (TRD §6.2): the state components live in `core:designsystem`; screens use them.

## Rules and edge cases

- **Network flapping:** the phone loses and regains the network several times within 2 seconds: no banner. Lost for
  longer: the banner, once; it does not re-animate on each short gap while it is up.
- **Wi-Fi on with mobile data off:** the phone has network; no banner.
- **A network Android cannot validate but that works** (spec 006's edge case): the service counts it as "Waiting for
  network", so the banner shows; the subtitle says the same today. Left as is; noted in Risks.
- **The skeleton and offline:** a list read from the local database loads offline as fast as online; no special
  case. A list loaded from the network shows its offline line (section 3), not the skeleton, once the phone is known
  to have no network.
- **A list that becomes empty while open** (the last archived chat unarchived): the empty state replaces the list at
  once (fades in), with no skeleton.
- **A very long empty-state line at 200 %:** wraps; the cluster shrinks to 60 % so the title, line and button fit
  above the nav bar on the OnePlus; the area scrolls if they still do not fit.
- **Crash during the fatal page itself:** counts as a crash; the page uses no core data, so it cannot loop on a core
  fault.
- **No free storage:** no crash file is written; the count still works, because it comes from Android's records.
- **Two crashes more than 60 seconds apart** do not trip the guard; each restart is a new connection, as today.
- **Right-to-left:** the skeleton's bars, the banner's icon and the empty state mirror; the `DarkRtl` render covers
  the conversation as today.

## Alternatives considered

- **A banner on every screen with a top app bar:** more consistent, but sub-screens are short visits and their
  actions say "Connect to …" already (items 17, 21, 24); the owner chose the four tabs and the conversation.
- **A snackbar when offline:** goes away by itself, so it cannot say the state lasts; the PRD asks for a banner.
- **A spinner in place of the skeleton:** what the chat list does today; the PRD asks for a skeleton, and a spinner
  makes the screen jump when rows replace it.
- **Showing the fatal page after one crash:** a single crash on a bad message is often fixed by the restart Android
  does anyway; two within a minute is TRD §14's rule.
- **Restart the core in the background without a page:** hides a fault the owner can do nothing about without logs.
- **A crash count written at crash time:** misses a core abort, which ends the process before any app code runs.
- **Only manual accessibility checks:** each later change could break them unseen; the automatic checks keep the
  floor.
- **AMOLED renders for every screen:** about 150 more images for little gain; AMOLED only changes surfaces, which the
  top-level screens and the conversation cover.

## Risks and limits

- **A bad network check shows the banner on a working network** (spec 006's "network Android cannot validate but that
  works"): the banner would say offline while messages still go out. If it happens, a triage line; the check stays
  the service's.
- **Any two crashes within a minute stop the core until Restart,** also crashes while in use, and nothing is
  received from WhatsApp while the page holds. A single crash is not shown; it is in the logs.
- **Crash loops slower than 60 seconds are not caught;** the app restarts as Android does today.
- **Crash files and personal data:** the stack is redacted with the logs' redaction; a test writes a crash with a
  fake number and message text in it and checks neither is in the file.
- **Accessibility checks may flag the design's own choices** (for example a low-contrast decorative cluster):
  decorative parts are hidden from TalkBack, so the checks skip them; anything left is decided with the owner, not
  silenced.
- **Part 2 is large:** it touches every screen of items 7 to 28. The plan splits it by module so each pull request
  stays reviewable.
- **Motion is judged by eye:** the recordings and the owner's word are the test; Roborazzi cannot show a spring.

## Acceptance criteria

Renders, the TalkBack walk and the motion moments are also checked by the `build.md` checklists.

| ID | When | Then | Checked by |
|---|---|---|---|
| AC-1 | A list screen in the table opens with rows ready within 300 ms | no skeleton is ever drawn; the rows show | screen test with the fake core's delay at 0 |
| AC-2 | A list screen's rows take 1 second | the skeleton shows from 300 ms to 1 s, in the list's shape, then rows fade in | screen test; Roborazzi render of the skeleton |
| AC-3 | The same with reduced motion | the skeleton has no shimmer and the rows replace it at once | screen test with the reduced-motion flag |
| AC-4 | A list screen has no rows | its empty state shows with the words in the table or the item's own | screen test per screen; Roborazzi renders |
| AC-5 | A list loaded from the network fails | "Couldn't load. Try again." (or the item's own) with Try again; a press loads once | screen test per screen with a failing fake |
| AC-6 | The phone has no network for 2 s | the banner slides in on Chats, Updates, Calls, Settings and the conversation, with that screen's words, and on no sub-screen | screen tests driving the network state; phone run with Wi-Fi and data off (`phone-tests.ps1`) |
| AC-7 | The network comes back | the banner slides out at once; "Connecting…" carries on in the subtitle | screen test; phone run |
| AC-8 | The network drops for 1.5 s | no banner | screen test with a fake clock |
| AC-9 | The phone has network and the connection is Connecting, Can't connect or syncing | no banner | screen test per status |
| AC-10 | The banner appears with TalkBack on | its text is announced once | screen test of the semantics (live region); TalkBack walk |
| AC-11 | The app crashes on an uncaught error | a crash file with types and frames and no error message is written; the newest five are kept | unit test with a fake number and message text in the error; instrumented test that crashes the app on purpose |
| AC-12 | Two exits counted as crashes within 60 s, then a start | the core is not started; the notification says "ZapFast stopped. Open to restart."; the app shows the fatal page | unit test of the guard with fake exit records; phone script (`scripts/crash-loop-check.ps1`) |
| AC-13 | Two crashes 61 s apart, or crashes only in the `:sample` process | the core starts as usual | unit test with fake exit records |
| AC-14 | The bridge's start call fails | the fatal page shows (spec question 1) | screen test with the fake core |
| AC-15 | A stop misses its deadline | no fatal page | unit test with the fake core |
| AC-16 | Restart, or an app update, after the page showed | "cleared at" is set; one later crash alone does not show the page | unit test |
| AC-17 | Back on the fatal page, then open again | ZapFast goes home; the page shows again | phone script (`scripts/crash-loop-check.ps1`) |
| AC-18 | Export logs before item 28 | the share sheet opens with a zip of crash files only, no database | instrumented test listing the zip's entries |
| AC-19 | A list loaded from the network while the phone has had no network for 2 s | its offline line shows; it loads by itself once the network is back | screen test per screen with that line |
| AC-20 | Any screen's tests run | Android's accessibility checks pass (targets, contrast, labels) | every screen test |
| AC-21 | Any screen at 2.0× font | nothing clips or overlaps | `DarkLargeFont` render per screen, reviewed |
| AC-22 | TalkBack on a chat row | it reads name, preview, time, unread and states, and offers Archive, Mark as read, Pin, Mute | semantics test; TalkBack walk |
| AC-23 | TalkBack on a bubble | sender (groups), summary, time, status; actions Reply and item 11's actions | semantics test; TalkBack walk |
| AC-24 | TalkBack on a list with pull to refresh | a Refresh action is offered and starts the same refresh | semantics test |
| AC-28 | Any gesture in section 7 | it has its TalkBack action or another way | semantics test on each gesture's screen |
| AC-25 | The build runs the lint rule | a fixed animation timing outside the allowed helpers fails the build | lint rule test with a sample file |
| AC-26 | The TalkBack walk | every journey in section 7 completes there and back by swiping only | checklist in `build.md` |
| AC-27 | The motion checklist | every DESIGN §7 and PRD §10.5 moment is seen on the phone, with and without reduced motion, or names the item it is left to | checklist in `build.md`; recordings watched by the owner |

## Concerns

- **TRD §8.8 asked for AMOLED renders of every screen;** the owner chose fewer (intent question 10) and said yes to
  changing TRD §8.8 in this pull request (spec question 4). Done here.
- **TRD §14 marks the send queue [VERIFY@M2];** the Chats banner's "will go out when you reconnect" rests on it.

## Questions for the owner

Each has a recommendation.

1. **A core that fails to start shows the fatal page too**, not only a crash loop (TRD §14's "fatal core start
   failure"), in place of today's "Can't connect. Tap to open" for that case. A connection failure after the core
   started stays "Can't connect". Recommendation: yes.
   **Answer (owner, 2026-12-24):** yes.

2. **Banner words for Updates, Calls and Settings:** "You're offline. New updates arrive when you reconnect.",
   "You're offline. You can't make or get calls until you reconnect." and "You're offline. Changes that need
   WhatsApp wait until you reconnect." Chats and the conversation keep the mock's words. Recommendation: yes.
   **Answer (owner, 2026-12-24):** yes.

3. **Pull to refresh for TalkBack:** a "Refresh" action on the Chats, Updates and Calls lists that does what pulling
   does, since pull to refresh is a gesture with no other way today. Recommendation: yes.
   **Answer (owner, 2026-12-24):** yes.

4. **TRD §8.8:** change it to match intent question 10 (every screen in Dark at 2.0×; AMOLED only for the top-level
   screens and the conversation), in this item's spec pull request. Recommendation: yes.
   **Answer (owner, 2026-12-24):** yes.

5. **Crash files:** keep the newest five, include them in the diagnostics export, and clear the crash count on an app
   update. Recommendation: yes.
   **Answer (owner, 2026-12-24):** yes.

6. **Empty words for the screens that have none** (the table in section 5: Locked chats, Starred, Forward, Media,
   links and docs, members to add, Blocked contacts, Calls, Labels). Recommendation: yes, as written.
   **Answer (owner, 2026-12-24):** yes.

7. **EGM review of this spec** before you accept it (installed for this task only, after your yes).
   Recommendation: yes.
   **Answer (owner, 2026-12-24):** yes.

8. **Words that claim only what ZapFast does** (from the EGM review). The fatal page's line becomes "ZapFast
   stopped more than once or couldn't start. Restart to try again." (the old line said it happened "when ZapFast
   started" and promised your chats are safe, which the page cannot check). The Settings banner becomes "You're
   offline. Some settings can't change until you reconnect." (settings are greyed out offline, not queued). The
   notification goes back to the intent's "ZapFast stopped. Open to restart." Recommendation: yes.
   **Answer (owner, 2026-12-24):** yes, with the review's fixes.

9. **Export logs before item 28 shares the crash files only** (from the EGM review). No redacted log file exists
   until item 28 builds its log writer, so "a plain share of the redacted logs" (intent question 7) can only hold
   the crash files until then. Recommendation: yes.
   **Answer (owner, 2026-12-24):** yes, with the review's fixes.

10. **Count every kind of crash** (from the EGM review). The guard reads Android's own record of the app's exits and
    counts uncaught errors, core panics and app-not-responding kills, since a core panic ends the process before
    any app code can count it. Any two within a minute stop the core until Restart, also during use. A small panic
    hook is added to the bridge for the logs. Recommendation: yes.
    **Answer (owner, 2026-12-24):** yes, with the review's fixes.

## Revisions

- 2026-12-24, EGM review: crash counting moved to Android's exit records with a hold until Restart; start failure
  named as the start call failing; banner tied to the network monitor; skeleton only while the core runs; shared
  state renders once in the design system; acceptance rows added; words in questions 8 to 10.
- 2026-12-24, plan part 1 (owner, plan questions 4 and 6): the soft burst is `primaryContainer`, as built; AC-12
  and AC-17 are shown by a phone script, since a test cannot crash the app it runs in.
