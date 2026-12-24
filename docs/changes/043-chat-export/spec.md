# Spec: chat export

**Status:** Draft
**EGM review:** not run
**Triage:** [TR-071](../../triage.md) · **Intent:** [intent.md](intent.md) · **Written:** 2026-12-24
**From:** [PRD §9.16](../../../PRD.md#916-chat-export-exp) F-EXP-1, F-EXP-2, F-EXP-3;
[PRD §11.4](../../../PRD.md#114-chat-info-contact-or-group); [TRD §7.9](../../../TRD.md#79-chat-export-f-exp);
[DESIGN](../../design/DESIGN.md) §11 "ExportChat", "ContactInfo", "GroupInfo", `screens/ExportChat-*.png`, §9 row 15
(split button) · [build order](../../README.md#build-order) item 27
**Modules:** [05 Chat info, groups and contacts](../../system-review/05-chat-info-groups-and-contacts.md),
[03 Conversation and messaging](../../system-review/03-conversation-and-messaging.md),
[09 Settings, privacy and security](../../system-review/09-settings-privacy-and-security.md),
[10 Platform](../../system-review/10-platform.md)

<!-- Status becomes: Accepted (owner, YYYY-MM-DD) | Superseded by change NNN.
     EGM review becomes the result line written by the egm-gate skill, or: skipped (role, YYYY-MM-DD): reason.
     It must be one of those two before the status is Accepted.
     Behaviour as a user or caller sees it. How to build it belongs in plan.md. -->

## Summary

The owner can export any chat or group from this phone, from the conversation's menu, contact info or group info.
The Export chat screen prepares a text transcript at once, or a ZIP with the attachments already downloaded here,
shows its progress with a wavy bar and a Cancel button, and then offers Save to… (Android's file picker) and Share
(Android's share sheet). One fork change lets the Android core start an export into ZapFast's private export
folder, count it first, write the phone's time zone and refuse chats under WhatsApp's Advanced chat privacy.

## Words used here

- **From [spec 019](../019-media-receive/spec.md#words-used-here):** the owner, the core (the Rust engine ZapFast
  runs on), the fork (the owner's copy of the core), the bridge (what passes commands and events between the core and
  the Android app), the fake core (the bridge's stand-in in tests), the primary phone, this device. **The local
  database** is the core's store of chats and messages on this device (spec 032's word).
- **From [spec 038](../038-privacy-and-security/spec.md#words-used-here):** the app lock, locked and unlocked (the
  app lock's state), leaves the screen, a locked chat, the folder (Locked chats). **ZapFast desktop** is the core's
  own desktop app.
- **An export** is one run that writes one chat to one file. **Text only** makes a `.txt` file; **With media** makes
  a `.zip` file. **The export screen** is DESIGN "ExportChat".
- **Saved here:** a message the local database holds. **Downloaded:** an attachment whose file is on this device.
- **The export folder** is a folder inside ZapFast's private cache that only the export uses. Nothing else is
  written there, and only it is offered to other apps for a share.
- **Advanced chat privacy** is WhatsApp's own per-chat setting (WhatsApp's protocol calls it "limit sharing"): when
  anyone in a chat turns it on, WhatsApp's apps stop everyone exporting that chat. A chat is **limited** while it is
  on.
- **The first sync check:** after linking, the core waits until it knows which chats are locked before it exports
  anything (the core's "privacy ready" state).
- **A short size** is Android's short file size in the phone's language: "1.2 MB", "214 MB", "3.4 GB".
- **Intent question N** is a question in [the intent](intent.md#open-questions); **spec question N** is one in
  [this spec's questions](#questions-for-the-owner).
- **Build-order items named here** ([build order](../../README.md#build-order)): 18 search and starred (spec 033,
  the conversation's overflow menu), 21 contacts (spec 036, contact info), 22 groups (spec 037, group info), 23
  privacy and security (spec 038, the app lock and locked chats), 29 states, accessibility and motion. **Step 3a** is
  [change 020](../020-expressive-overhaul/spec.md)'s conversation step (TR-052, change 025).

## Decisions taken from the intent

- One fork change lets the Android core start an export, written to ZapFast's export folder; the owner saves or
  shares it from there (intent question 1).
- F-EXP-3's "allow export" is the app lock: exports are refused, and a running one stops, while the app lock is
  locked; locked chats are never exported (intent question 2). The PRD edit is the owner's.
- A limited chat cannot be exported: its Export chat row is greyed out, because this spec finds that a linked device
  is told (intent question 3; see "Advanced chat privacy").
- A locked chat has no Export chat row until it is unlocked (intent question 4).
- Export chat is in the conversation's menu, contact info and group info, for chats and groups, archived or not;
  never for channels (intent question 5).
- The screen opens with Text only chosen and prepares it at once; With media prepares the ZIP; Share and Save to…
  turn on when the file is ready (intent question 6).
- The core counts first: messages saved here, attachments downloaded, their total size and the ones not downloaded
  (intent question 7).
- The core's file format stays, in the phone's time zone, named in the header; files are named "ZapFast chat with
  {chat name}" (intent question 8).
- Nothing is fetched for an export; a line says how many attachments were not downloaded (intent question 9).
- The file is deleted after Save when the owner leaves the screen, kept up to an hour after a Share, and cleared at
  the next start; Back during an export asks first (intent question 10).
- Hands-on runs follow AC-24 (intent question 11).

## What will change

### Where Export chat is offered (intent questions 4 and 5)

- **The conversation's overflow menu** (item 18 creates it; later items add rows): **Export chat** (`ios_share`),
  after Search and Starred messages.
- **Contact info** (item 21): the **Export chat** row (`ios_share`) in the segmented list DESIGN "ContactInfo"
  draws, after Lock chat and before Block.
- **Group info** (item 22): an **Export chat** row (`ios_share`) in its own segmented list just before the list in
  `error` (Exit group). A group the owner has left still has it, for what is saved here.
- **Not offered:** channels (item 24's feed has no such row); a locked chat, in all three places, until it is
  unlocked; the chat with the owner's own number is offered like any other.
- **Greyed out** (shown, not tappable, with a supporting line): a limited chat, "Someone in this chat turned on
  Advanced chat privacy". TalkBack reads the row's name, then that line, then "Disabled".
- **Archived chats** are offered like any other. Offline or not connected changes nothing: the export reads only
  the local database.

### The export screen (DESIGN ExportChat)

- **Top bar:** back (`arrow_back`), title **"Export chat"**, subtitle **"{chat name} · {N} messages saved on this
  device"** ("1 message"), with N in the phone language's grouping ("1,284"). While the count runs, the subtitle is
  the chat name alone.
- **Two cards**, one chosen at a time, as a radio group:
  - **Text only** (`description`): ".txt", then ".txt · {short size}" once its file is ready. Outlined when not
    chosen.
  - **With media** (`folder_zip`): ".zip · about {short size}", the text file's size (or, before it is ready, none)
    plus the downloaded attachments' total. Shown chosen as DESIGN draws it (`primaryContainer`, a 2 dp `primary`
    ring, `check_circle`); the chosen card always takes this look, whichever it is.
- **The note** under the cards: **"Only media already downloaded is included."**, and when at least one attachment
  is not downloaded, a second line **"{M} attachments aren't on this phone and won't be included."** ("1
  attachment isn't…").
- **The progress card**, under the note, for the chosen card's file:
  - **Counting:** "Getting ready…" with an indeterminate wavy bar.
  - **Exporting:** **"Exporting…"**, a **Cancel** text button, the wavy linear bar, and **"{done} of {N} messages"**,
    with **" · {A} attachments"** added for With media (DESIGN's "342 of 1,284 messages · 96 attachments").
  - **Ready:** "Export ready", the bar full, and "{N} messages · {A} attachments · {short size}" (the attachments
    part only for With media).
  - **Stopped by Cancel:** "Export stopped" with a **Start again** button.
  - **Stopped and failed states:** see "Rules and edge cases"; each has a reason line and, where the owner can do
    something, a button.
- **The bottom bar:** **Share** (filled tonal, `share`) and **Save to…** (filled, `download`), each disabled until
  the chosen card's file is ready. DESIGN's split button (§9 row 15) is not used: two buttons match the mock and
  each does one thing.
- **Choosing a card:** the screen keeps at most one file of each kind while it is open. Choosing a card whose file
  is ready shows it ready at once. Choosing a card whose file is not ready stops any running export (no question:
  the owner chose another kind) and starts that card's export. Choosing the card already chosen does nothing.
- **Empty chat:** with no messages saved here, both cards are disabled, the progress card says "No messages from
  this chat are saved on this device.", and Share and Save to… stay disabled.

### Counting first (intent question 7)

- The screen asks the core for the chat's counts as it opens: messages saved here (as the export will write them),
  attachments downloaded and their total size, attachments not downloaded. The answer comes before the first
  export starts, and the screen shows the subtitle, the With media size and the note's second line from it.
- The counts are of the moment they are taken. Messages that arrive later are not exported (the core's rule today),
  and the subtitle is not updated while the screen is open.

### The file (intent questions 8 and 9)

- **Format:** the core's lines as today ("24/12/2026, 21:15:02 - Name: text", "[edited]", the attachment lines and
  the readable forms of polls, locations, contact cards and documents), with every time in the phone's time zone at
  the moment the export starts.
- **Header**, in this order:
  1. "ZapFast chat export: {chat name}"
  2. "Times are in the phone's time zone, {zone ID}." (for example "Asia/Kolkata")
  3. "Only messages saved on this device are included."
  4. With media only, when at least one attachment is not downloaded: "{M} attachments were not downloaded to this
     device and are not included."
- **Inside the ZIP:** `_chat.txt` and `media/` as today.
- **File name:** "ZapFast chat with {chat name}.txt" or ".zip". The chat name is the one the top bar shows. Any of
  `/ \ : * ? " < > |` and control characters become "_", runs of spaces become one, and the name is cut to 80
  characters without splitting a character; emoji stay. A chat with no name to show is "ZapFast chat". The owner
  can change the name in Save to…'s picker.
- **ZapFast desktop's export** keeps its UTC header and lines (see "The fork change").

### Save to… (F-EXP-2)

- Opens Android's own "save a document" picker with the file name and its type (`text/plain` or
  `application/zip`). ZapFast opens and comes back from it: it is not leaving the screen in spec 038's words, so the
  app lock does not lock while it is up.
- **Saved:** ZapFast copies the file into the place picked and shows the snackbar **"Saved"**. Share and Save to…
  stay on, for another copy.
- **Cancelled:** nothing happens; the file stays ready.
- **Failed** (the picked place refused the write, or ran out of space): "Couldn't save the file. Try again." The
  partly written copy is removed where Android lets ZapFast remove it.

### Share (F-EXP-2)

- Opens Android's share sheet (titled **"Share chat"**) with the one file, read-only, with its type. Only the export
  folder is offered to other apps this way; the media folder spec 019 offers stays as it is.
- Opening the sheet, and the app the owner picks, is leaving the screen in spec 038's words: the app lock may lock
  ZapFast after its delay while the owner is in the other app. The other app keeps its read access to the file for
  as long as Android grants it.
- **No app to share with:** "No app on this phone can receive this file."

### The temporary files and leaving the screen (intent question 10)

- **Back** (the top bar's or the phone's) **during an export** asks **"Stop the export?"** with **"Stop"** and
  **"Keep exporting"**. Stop cancels it, deletes its partial file and leaves the screen; Keep exporting closes the
  dialog. When no export is running, Back leaves at once.
- **Leaving the screen** deletes every file the screen made, except one that was shared less than an hour before: it
  is deleted an hour after its last share, or at the next start of ZapFast if ZapFast was not running then.
- **ZapFast's start** empties the export folder.
- **Going home or to another app during an export:** the export goes on while ZapFast runs; coming back shows its
  state. If Android ended ZapFast meanwhile, the export is gone and its partial file is deleted at the next start.
  No notification is shown for an export (spec question 2).
- **One export at a time** in the whole app: the screen can only be open for one chat at once (opening Export chat
  for a second chat while one runs is not possible, because the first screen is on top of the stack).

### The app lock (F-EXP-3; intent question 2)

- While the app lock is locked, the core refuses exports, and a running export stops at once and deletes its
  partial file. ZapFast tells the core each time the app lock locks and unlocks; with the app lock off, exports are
  always allowed.
- After unlocking, the export screen shows **"The export stopped when ZapFast locked."** with **Start again**.
  Files already ready stay ready.
- PRD F-EXP-3's proposed wording, for the owner to make: "Exports are refused, and a running export stops, while
  the app lock is locked; locked chats are never exported."

### Locked chats (intent question 4)

- A locked chat has no Export chat row anywhere (see "Where Export chat is offered"). The core refuses one even if
  asked.
- **Locked while its screen is open** (from this device or the primary phone): the export stops, its files are
  deleted, the screen closes and the screen under it shows the snackbar **"Locked chats can't be exported"**.

### Advanced chat privacy (intent question 3)

- **A linked device is told.** WhatsApp's protocol tells a linked device in four ways, all in the library the core
  uses (whatsapp-rust at the commit the fork pins): each chat's record in the history sync after linking carries
  whether sharing is limited; a protocol message of type "limit sharing" arrives when someone turns it on or off;
  each message's context carries the setting with its time; and a group's details (fetched and pushed) carry it.
  The core reads none of these today; the fork change does.
- A limited chat's Export chat row is greyed out (see above). The core refuses an export of it.
- **Turned on while its screen is open:** the export stops, its files are deleted, and the progress card says
  **"Someone in this chat turned on Advanced chat privacy, so it can't be exported."** with both cards, Share and
  Save to… disabled.
- **Turned off:** the row comes back on as soon as the core hears of it.
- Nothing else of Advanced chat privacy is built here (WhatsApp's apps also stop media saving automatically and
  some AI features in such chats); see "What will not change".

### Accessibility (DESIGN §13)

- The two cards are a radio group: each reads its name, its file type and size, "Selected" or "Not selected".
- The progress card is a live region: TalkBack says "Export started", then at most one update every 10 seconds
  ("342 of 1,284 messages"), then "Export ready" or the reason it stopped. The wavy bar has the same words as its
  description.
- Every button and row is at least 48 dp, works with a keyboard and switch access, and keeps its words at 200 %
  font size (the cards grow; nothing is cut).
- Item 29 sets the reduced-motion rule for the wavy bar; until it does, the bar follows spec 038's and DESIGN's
  motion tokens as other screens do.

### Bridge (module 10)

What a caller sees; the plan says how.

- **Commands:** count a chat; start an export (chat, text or with media, the file name); cancel the export; allow
  or refuse exports (the core's `SetChatExportAllowed`).
- **Events:** the counts (or why there are none: not ready, locked, limited); progress (messages, attachments,
  missing); finished, with the file's path and size and the final counts, or the reason it failed (cancelled,
  refused while locked, chat locked, chat limited, not ready, out of space, other).
- **Chats** gain whether they are limited, next to item 23's locked mark, so rows can be greyed out without asking.
- **The fake core** does each of these, including an empty chat, a chat of 50,000 messages, attachments not
  downloaded, a slow export, cancel at any point, out of space, failure, the app lock locking mid-export, the chat
  being locked mid-export, a chat turning limited mid-export, and the first sync check not done.

### The fork change (intent questions 1, 3, 7, 8, 9; spec question 1)

One fork pull request, one move of the core's pointer, bundled after the fork changes already agreed (TR-036). What
it adds, as a caller sees it:

- **Starting on Android:** a command, in the core build, that starts an export of a chat into the export folder
  under a file name the app gives, with no dialog. The app names the export folder once when it starts the core; the
  command refuses a name with a path in it, and writes nowhere else. The desktop's folder rule (no folder inside
  ZapFast's data) stays for the desktop's command.
- **Counting:** a command that answers a chat's counts (above) quickly from the local database, without reading the
  files themselves.
- **Time zone:** the Android command takes the phone's time zone and writes the header and every line in it.
- **Not downloaded:** the Android command writes the header's line 4.
- **Limited chats:** the core keeps, for each chat, whether it is limited and the time of that setting, from the
  four sources under "Advanced chat privacy", the newest setting winning; it passes the mark with the chat, and the
  Android command and the count refuse a limited chat.
- **ZapFast desktop:** its behaviour stays as it is. Its export command, dialog, UTC format and header are
  unchanged, and it does not read the new limited mark, so it can still export a limited chat (spec question 1).

## What will not change

- **The core's export engine:** the read-only connection, oldest first, the line format, `_chat.txt` and `media/`,
  cancel within a second, no half-written file. Only the times, the header and the start change.
- **Fetching:** nothing is fetched from WhatsApp, history or media, for an export (intent question 9).
- **Other Advanced chat privacy effects:** automatic media saving, media downloads and every other screen behave as
  today in a limited chat. Items that want them use the core's new mark.
- **The media folder and its file provider path** (spec 019): unchanged.
- **Permissions:** none added. Save to… and Share need none.
- **ZapFast desktop's export:** unchanged.
- **Channels:** never exported.

## Rules and edge cases

- **The first sync check not done:** the screen's progress card says "ZapFast is still finishing its first sync.
  Try again in a few minutes." with **Try again**, and both cards are disabled until the count succeeds.
- **Not enough free space:** before starting, the screen compares the estimate (the text file's size, or for With
  media the With media estimate) with the phone's free space plus a 50 MB margin. Short: "There isn't enough free
  space on this phone. This export needs about {short size}." and nothing starts. A write that runs out of space
  anyway stops with the same words and deletes its partial file.
- **Failure of any other kind:** "Couldn't export this chat." with **Try again**. Nothing of the message's content,
  the chat's name or number goes into the log (F-SEC-8); the log gets the reason's kind and the counts.
- **Very long chats:** the export streams; 50,000 messages and 10 GB of attachments must work (AC-15). A ZIP over
  4 GB uses ZIP64 (the plan checks the core's ZIP writer does).
- **Attachments with the same name:** kept apart, as the core does today (a number before each).
- **Names:** accented, emoji, right-to-left and very long chat names are kept in the header as they are, and in the
  file name as "The file" says.
- **Deleted for everyone, edited, view-once:** written as the core writes them today ("This message was deleted",
  "[edited]"). View-once media is never in the ZIP, as the core never keeps it downloaded.
- **The chat deleted** (from the primary phone) while its screen is open: the export stops, files are deleted, and
  the screen closes with the snackbar "This chat is no longer on this device".
- **Unlinked or logged out** while the screen is open: the export stops, its files are deleted with the rest of
  ZapFast's data, as Unlink does today.
- **Rotation, a split window, dark and light:** the screen keeps its state; the export goes on.
- **Saving twice, sharing twice, or saving after sharing:** each works; the file stays until the rules above delete
  it.
- **Two kinds ready:** both are kept until the screen is left; Save to… and Share act on the chosen card's file.

## Alternatives considered

- **Fetch older history and media for the export:** out by intent question 9; it would send requests to WhatsApp
  and to the primary phone the owner did not ask for, and an export could take hours.
- **Let Save to… pick the place first and write there** (the desktop's way): the core would need write access
  through Android's document URIs, and Share would need a second copy anyway. Writing to the private folder first
  gives both from one file (TRD §7.9).
- **A per-chat "allow export" switch:** WhatsApp has none; the core's switch is account-wide, and the app lock is
  what the owner chose it to mean (intent question 2).
- **A split button** (DESIGN §9 row 15): it would hide one of two equal actions behind a menu.
- **Refusing limited chats in ZapFast desktop too:** it changes the desktop's behaviour, which the intent keeps
  unchanged; spec question 1 asks.
- **A notification while exporting in the background:** most exports end in seconds; it needs a foreground service
  type and notification rules for little gain (spec question 2).

## Risks and limits

- **Shared files outlive ZapFast's control:** an app the owner shares with may keep a copy. That is the owner's
  choice when sharing; ZapFast removes only its own copy.
- **The limited mark can lag:** a chat turned limited while ZapFast was offline is marked when the next message,
  protocol message or group details arrive. Until then, Export chat stays on. Saved messages are what any linked
  device already holds; the risk is a file made against the chat's wish. The core reads all four sources to keep
  the gap short.
- **The count is an estimate for size:** text size is known only once the file is written; With media's size is
  "about".
- **Big exports fill the phone:** the free-space check and deleting files on leaving limit this.
- **Android may end ZapFast during a long export in the background:** the export is lost and must be started
  again; nothing half-written stays.
- **Time zone:** a chat that spans a daylight-saving change in the phone's zone is written in that zone's local time
  at each message; zones with no daylight saving (India) are not affected.

## Acceptance criteria

| ID | When | Then | Checked by |
|---|---|---|---|
| AC-1 | A chat's overflow menu, contact info and group info | Export chat in each, as placed under "Where Export chat is offered"; none for a channel | Screen tests; walk-through |
| AC-2 | A locked chat (folder open) | No Export chat row in any of the three places | Screen tests |
| AC-3 | A limited chat | The row greyed out with its line; TalkBack says "Disabled" | Screen tests |
| AC-4 | Opening the export screen | "Getting ready…", then the subtitle with N, Text only chosen and exporting at once | View model and screen tests |
| AC-5 | Text only finishes | "Export ready", ".txt · {size}", Share and Save to… on | View model and screen tests |
| AC-6 | Choosing With media during a text export, then Text only after the ZIP is ready | The text export stops; the ZIP starts with attachment counts; back on Text only its ready file shows without a new export | View model tests |
| AC-7 | Cancel during an export, then Start again | "Export stopped", no partial file; Start again begins a new export | View model tests; fake core |
| AC-8 | Back during an export: Keep exporting, then Stop | The dialog closes and the export goes on; Stop cancels, deletes and leaves | Screen tests |
| AC-9 | Save to…: saved, cancelled, failed | "Saved" and the file copied; nothing; "Couldn't save the file. Try again." | Instrumented test with a fake picker; walk-through |
| AC-10 | Share | The share sheet with one read-only file of the right type; an app can read it | Instrumented test; walk-through |
| AC-11 | Leaving after Save; after Share; ZapFast restarted | The file deleted; kept, deleted an hour after the share; the export folder empty | Unit tests of the clean-up with a fake clock; instrumented test |
| AC-12 | App lock locks during an export, then unlock | The export stops and its partial file is gone; "The export stopped when ZapFast locked." with Start again | View model tests; fake core; walk-through |
| AC-13 | The chat is locked during an export | The screen closes; "Locked chats can't be exported" | View model tests; fake core |
| AC-14 | The chat turns limited during an export, then not limited | The stopped card, everything disabled; later the row is on again | View model tests; fake core; core tests |
| AC-15 | A chat of 50,000 messages, 10 GB of attachments (fake core); a real chat of a few hundred messages | Progress moves, memory stays flat, the file opens in a text viewer and an archive app | Fake core test; walk-through |
| AC-16 | The file's header and lines | The four header lines as written; times in the phone's zone; "{M} attachments were not downloaded…" only when M > 0 and only in the ZIP | Core tests |
| AC-17 | File names with `/`, `:`, emoji, 200 characters, no name | As "The file" says | Unit tests |
| AC-18 | Free space short, before and during | The words under "Rules and edge cases"; nothing left behind | View model tests; fake core |
| AC-19 | First sync check not done | The "first sync" card; Try again works once it is done | View model tests; fake core |
| AC-20 | An empty chat | Both cards disabled with the empty words | Screen tests |
| AC-21 | TalkBack, 200 % font, keyboard | As "Accessibility" says | Screen tests; walk-through |
| AC-22 | Dark and light | The Roborazzi images match `screens/ExportChat-*.png` (DESIGN §13) | Screenshot tests |
| AC-23 | The core: Android command, count, time zone, limited mark from each of the four sources, refusals; ZapFast desktop's export | As "The fork change" says; the desktop's export tests still pass unchanged | Core tests in the fork |
| AC-24 | Hands-on runs (intent question 11) | Only the chat the owner names for the run is exported; saved only to the folder and shared only to the app the owner says; every copy deleted after; nothing from it in the repository, logs or screenshots | Walk-through record in build.md |
| AC-25 | Logs during every run above | No message text, names, numbers, JIDs or file names in the log (F-SEC-8) | Log check in the instrumented tests |

## Concerns

- **PRD F-EXP-3** says "the chat's allow export setting"; intent question 2 changed what it means. The PRD edit is
  the owner's (proposed wording under "The app lock").
- **TRD §7.9** says the core writes to the cache with no new command; this spec adds the Android command and the
  export folder, because the core today starts exports only through the desktop dialog. The TRD edit is the
  owner's.
- **Other items and Advanced chat privacy:** WhatsApp's apps also stop automatic media saving in a limited chat.
  ZapFast does not (item 12's automatic downloads, item 13's saving). The new mark makes it possible; whether to do
  it belongs to those items, and is not asked here.
- **Spec 038's "leaves the screen"** lists the document picker among the screens ZapFast comes back from; this spec
  counts Android's "save a document" picker the same way. Item 23's plan should name it.

## Questions for the owner

1. **ZapFast desktop and limited chats.** The fork change marks limited chats and the Android export refuses them.
   ZapFast desktop (the core's own app) keeps exporting them, because the intent keeps the desktop unchanged.
   Recommendation: leave the desktop as it is.
   **Answer (owner, date):**
2. **No notification for a running export.** An export going on while ZapFast is in the background shows no
   notification, and is lost if Android ends ZapFast. Recommendation: no notification; most exports take seconds,
   and Start again is one tap.
   **Answer (owner, date):**
3. **EGM review.** Run the repository's fresh-reader review of this spec before you accept it. Recommendation: yes,
   as for items 22 to 25.
   **Answer (owner, date):**

## Revisions

None.
