# Spec: chat export

**Status:** Accepted (owner, 2026-12-24)
**EGM review:** spec 2026-12-24: 0 blocker, 46 major, 35 nit; 33 fixed, 7 contested, 1 escalated, 5 declined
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

The owner can export any chat or group from this phone that is not locked or limited (never a channel), from the
conversation's menu, contact info or group info. The Export chat screen prepares a text transcript at once, or a ZIP
with the attachments already downloaded here, shows its progress with a wavy bar and a Cancel button, and then offers
Save to… (Android's file picker) and Share (Android's share sheet). One fork change lets the Android core start an
export into ZapFast's private export folder, count it first, write the phone's time zone and refuse chats under
WhatsApp's Advanced chat privacy.

## Words used here

- **From [spec 019](../019-media-receive/spec.md#words-used-here):** **the owner**, **the core** (the Rust engine
  ZapFast runs on), **the fork** (the owner's copy of the core), **the bridge** (what passes commands and events
  between the core and the Android app), **the fake core** (the bridge's stand-in in tests), **the primary phone**,
  **this device**. **The local database** is the core's store of chats and messages on this device (spec 032's word).
- **From [spec 038](../038-privacy-and-security/spec.md#words-used-here):** **the app lock**, **locked** and
  **unlocked** (the app lock's state), **leaves the screen** (no ZapFast screen is visible any more), **a locked
  chat**, **the Locked chats folder**. A chat is **removed from Locked chats** when the owner turns its lock off.
  **ZapFast desktop** is the core's own desktop app.
- **An export** is one run that writes one chat to one file. **Text only** makes a `.txt` file; **With media** makes
  a `.zip` file. **The export screen** is DESIGN "ExportChat".
- **Closes the export screen:** the screen is removed from the stack (Back, Stop in the Back dialog, or one of the
  closes under "The export screen's states"). Going home or to another app is leaving the screen, not closing it.
- **Saved here:** a message the local database holds. **Downloaded:** an attachment the local database marks as
  downloaded; the export finds out whether its file is still on this device when it writes it.
- **The export folder** is a folder inside ZapFast's private cache that only the export uses. Of ZapFast's folders,
  it is the only one offered for sharing; the media folder is offered only for opening (spec 019).
- **Advanced chat privacy** is WhatsApp's own per-chat setting (WhatsApp's protocol calls it "limit sharing"): when
  anyone in a chat turns it on, WhatsApp's apps stop everyone exporting that chat. A chat is **limited** while it is
  on.
- **The first sync check:** after linking, the core waits until it knows which chats are locked before it exports
  anything (the core's "privacy ready" state, fork `src/worker/chat_export.rs`).
- **A short size** is Android's short file size in the phone's language: "1.2 MB", "214 MB", "3.4 GB".
- **The core-only build** is the core built with `--no-default-features --features core`, as the Android app uses it.
- **Intent question N** is a question in [the intent](intent.md#open-questions); **spec question N** is one in
  [this spec's questions](#questions-for-the-owner).
- **Build-order items named here** ([build order](../../README.md#build-order)): 12 automatic downloads, 13 media
  send, 15 share sheet and links, 16 notifications, 18 search and starred (spec 033, the conversation's overflow
  menu), 21 contacts (spec 036, contact info), 22 groups (spec 037, group info), 23 privacy and security (spec 038,
  the app lock and locked chats), 24 Updates tab, 28 settings and diagnostics, 29 states, accessibility and motion.

## Decisions taken from the intent

- One fork change lets the Android core start an export, written to ZapFast's export folder; the owner saves or
  shares it from there (intent question 1).
- F-EXP-3's "allow export" is the app lock: exports are refused, and a running one stops, while the app lock is
  locked; locked chats are never exported (intent question 2). Limited chats are never exported either (intent
  question 3). The PRD edit is the owner's.
- A limited chat cannot be exported: its Export chat row is greyed out, because a linked device is told when a chat
  is limited (intent question 3; the sources are cited under "Advanced chat privacy").
- A locked chat has no Export chat row until it is removed from Locked chats (intent question 4).
- Export chat is in the conversation's menu, contact info and group info, for chats and groups, archived or not;
  never for channels (intent question 5).
- The screen opens with Text only chosen and prepares it at once; With media prepares the ZIP; Share and Save to…
  turn on when the file is ready (intent question 6).
- The core counts first: messages saved here, attachments downloaded, their total size and the ones not downloaded
  (intent question 7).
- The core's file format stays, in the phone's time zone, named in the header; files are named "ZapFast chat with
  {chat name}" (intent question 8).
- Nothing is fetched for an export; when a ZIP finishes with gaps, the screen says how many attachments were not
  included (intent question 9).
- The file is deleted after Save when the owner closes the export screen, kept up to an hour after a Share, and
  cleared at the next start; Back during an export asks first (intent question 10).
- Hands-on runs follow AC-24 (intent question 11).
- One export runs at a time; starting another stops the first (owner, 2026-12-24, EGM review).

## What will change

### Where Export chat is offered (intent questions 4 and 5)

- **The conversation's overflow menu** (item 18 creates it; later items add rows): **Export chat** (`ios_share`),
  after Search and Starred messages.
- **Contact info** (item 21): the **Export chat** row (`ios_share`) in the segmented list DESIGN "ContactInfo"
  draws, after Lock chat and before Block.
- **Group info** (item 22): an **Export chat** row (`ios_share`) in its own segmented list just before the list
  coloured `error` that holds Exit group. A group the owner has left still has it, for what is saved here.
- **Offered like any other:** archived chats, the chat with the owner's own number, and a group the owner has left.
  Offline or not connected changes nothing: the export reads only the local database.
- **Not offered:** channels (item 24's feed has no such row); a locked chat, in all three places, until it is
  removed from Locked chats.
- **Greyed out** (shown, not tappable, with a supporting line): a limited chat, "Someone in this chat turned on
  Advanced chat privacy". TalkBack reads the row's name, then that line, then "Disabled".

### The export screen (F-EXP-1; DESIGN ExportChat)

- **Top bar:** back (`arrow_back`), title **"Export chat"**, subtitle **"{chat name} · {N} messages saved on this
  device"** ("1 message"), with N in the phone language's grouping ("1,284"). While the count runs, the subtitle is
  the chat name alone.
- **Two cards**, one chosen at a time, as a radio group:
  - **Text only** (`description`): ".txt", then ".txt · {short size}" once its file is ready.
  - **With media** (`folder_zip`): ".zip · about {short size}", the downloaded attachments' total, plus the text
    file's size once Text only's file is ready.
  - **The chosen card** takes DESIGN's chosen look (`primaryContainer`, a 2 dp `primary` ring, `check_circle`); the
    other card is outlined.
- **The note** under the cards: **"Only media already downloaded is included."**, and when the count finds at least
  one attachment not downloaded, a second line **"{M} attachments aren't on this phone and won't be included."** ("1
  attachment isn't…").
- **The progress card**, under the note, for the chosen card's file, in one of the states below.
- **The bottom bar:** **Share** (filled tonal, `share`) and **Save to…** (filled, `download`), on only where the
  state table says. DESIGN's split button (§9 row 15) is not used: two buttons match the mock and each does one
  thing.
- **Choosing a card:** the screen keeps at most one file of each kind while it is open; Save to… and Share act on
  the chosen card's file. Choosing a card whose file is ready shows it ready at once. Choosing a card whose file is
  not ready stops any running export (no question: the owner chose another kind) and starts that card's export.
  Choosing the card already chosen does nothing.
- **One export at a time** in the whole app: the core runs one. Starting an export while another runs, for this
  chat or another, stops the running one; its screen, if still open under the new one, shows "Export stopped" with
  Start again. Each export is numbered, and the screen acts only on its own export's events.

### The export screen's states

| State | Progress card words | Its button | Cards | Share, Save to… |
|---|---|---|---|---|
| Counting | "Getting ready…", indeterminate wavy bar | none | off | off |
| First sync not done | "ZapFast is still finishing its first sync. Try again in a few minutes." | Try again | off | off |
| Empty chat | "No messages from this chat are saved on this device." | none | off | off |
| Exporting | "Exporting…", wavy bar, "{done} of {N} messages", " · {A} attachments" for With media | Cancel | on | off |
| Ready | "Export ready", bar full, "{N} messages · {A} attachments · {short size}" (attachments only for With media); for a ZIP with gaps, a line "{M} attachments weren't on this phone and aren't included." | none | on | on |
| Saving | "Saving…", indeterminate wavy bar | none | off | off |
| Stopped | "Export stopped" | Start again | on | off |
| Stopped by the app lock | "The export stopped when ZapFast locked." | Start again | on | off |
| Not enough space | "There isn't enough free space on this phone. This export needs about {short size}." (With media) or "There isn't enough free space on this phone." (a write that ran out) | Try again | on | off |
| Failed | "Couldn't export this chat." | Try again | on | off |
| Limited | "Someone in this chat turned on Advanced chat privacy, so it can't be exported." | none | off | off |

N and A in Exporting come from the core when that export starts, and done never passes N. These close the export
screen instead of showing a state, with a snackbar on the screen under it: the chat locked ("Locked chats can't be
exported"), the chat deleted ("This chat is no longer on this device"). Unlinking or logging out closes it as Unlink
does today.

### Counting first (intent question 7)

- The screen asks the core for the chat's counts as it opens: messages saved here (as the export will write them),
  attachments marked downloaded and their total size, attachments not downloaded. The count reads the local
  database only, not the files. The screen shows the subtitle, the With media size and the note's second line from
  it.
- The count is an estimate: a file marked downloaded may have been removed from the cache since. The Ready state's
  missing count comes from the export itself and is the one that counts.
- Each export writes the messages saved here when it starts. The subtitle is not updated while the screen is open.

### The file (intent questions 8 and 9)

- **Format:** the core's lines as today ("24/12/2026, 21:15:02 - Name: text", "[edited]", the attachment lines and
  the readable forms of polls, locations, contact cards and documents), with every time in the phone's time zone at
  the moment the export starts.
- **Header**, in this order:
  1. "ZapFast chat export: {chat name}"
  2. "Times are in the phone's time zone, {zone ID}." (for example "Asia/Kolkata")
  3. "Only locally saved messages are included." (the core's own line)
  4. With media only: "Some attachments were not downloaded to this device and are not included." when the count
     found any. Each missing attachment keeps the core's own "attachment unavailable" line where it was sent.
- **Inside the ZIP:** `_chat.txt` and `media/` as today. ZIP64 is already used for large entries (fork
  `src/archive/chat_export.rs`, `large_file(true)`).
- **File name:** "ZapFast chat with {chat name}.txt" or ".zip". The chat name is the one the top bar shows. Any of
  `/ \ : * ? " < > |`, control characters and Unicode direction marks (U+200E, U+200F, U+202A to U+202E, U+2066 to
  U+2069) become "_" or are removed; runs of spaces become one; leading dots and trailing dots and spaces are
  removed. The chat name is cut to 200 bytes of UTF-8 at the end of a whole character as the phone draws it (an
  emoji with its joiners stays whole). A chat with nothing left to show is "ZapFast chat". The owner can change the
  name in Save to…'s picker.
- **A new export never replaces a file that was shared less than an hour before**, even for the same chat and kind:
  the other app may still be reading it.
- **ZapFast desktop's export** keeps its UTC header and lines (see "The fork change").

### Save to… (F-EXP-2)

- Before opening, ZapFast checks the file is still there; if Android removed it from the cache, the progress card
  shows the Failed state.
- Opens Android's own "save a document" picker with the file name and its type (`text/plain` or
  `application/zip`). ZapFast opens and comes back from it: it is not leaving the screen in spec 038's words, so the
  app lock does not lock while it is up.
- **Saved:** ZapFast copies the file into the place picked, showing the Saving state, then the snackbar **"Saved"**.
  Share and Save to… stay on, for another copy. Back during Saving asks as during an export; the app lock locking
  during Saving stops the copy as it stops an export.
- **Cancelled:** nothing happens; the file stays ready.
- **Failed** (the picked place refused the write, or ran out of space): "Couldn't save the file. Try again." ZapFast
  deletes the partly written copy when the picked place allows deleting it.

### Share (F-EXP-2)

- Before opening, ZapFast checks the file is still there, as for Save to….
- Opens Android's share sheet (titled **"Share chat"**) with the one file, read-only, with its type.
- Opening the sheet, and the app the owner picks, is leaving the screen in spec 038's words: the app lock may lock
  ZapFast after its delay while the owner is in the other app. The other app can read the file while it exists:
  for up to an hour, or until ZapFast's next start.
- **No app to share with:** "No app on this phone can receive this file."

### The temporary files and closing the screen (intent question 10)

- **Back** (the top bar's or the phone's) **during an export or Saving** asks **"Stop the export?"** with **"Stop"**
  and **"Keep exporting"**. Stop cancels it and closes the export screen; Keep exporting closes the dialog. When
  nothing is running, Back closes the screen at once.
- **Closing the export screen** deletes every file the screen made, except one that was shared less than an hour
  before: it is deleted an hour after its last share, or at the next start of ZapFast if ZapFast was not running
  then. Leaving the screen (going home, another app) deletes nothing.
- **ZapFast's start** empties the export folder.
- **Going home or to another app during an export:** the export goes on while the connection service runs (it is
  already a foreground service with its own notification, system review 08); coming back shows its state. With the
  app lock on, the export stops when the lock's delay passes, as "The app lock" says. If the connection service
  stops (the owner stops ZapFast, or Android ends it), the export stops with it, and the next start empties the
  export folder. No notification is shown for an export (spec question 2).

### The app lock (F-EXP-3; intent question 2)

- While the app lock is locked, the core refuses exports, and a running export or Saving stops at once. ZapFast
  tells the core each time the app lock locks and unlocks; with the app lock off, exports are always allowed. The
  core starts with exports refused until ZapFast tells it the app lock's state (fork `src/worker/chat_export.rs`,
  `allowed` starts false).
- After unlocking, the export screen shows the "Stopped by the app lock" state. Files already ready stay ready:
  while locked, the app lock covers every ZapFast screen, so they cannot be saved or shared until it is unlocked.
- PRD F-EXP-3's proposed wording, for the owner to make: "Exports are refused, and a running export stops, while
  the app lock is locked; locked chats and chats under Advanced chat privacy are never exported."

### Locked chats (intent question 4)

- A locked chat has no Export chat row anywhere (see "Where Export chat is offered"). The core refuses one even if
  asked.
- **Locked from the primary phone while its screen is open** (on this device the export screen sits above the
  chat's Lock chat switch): the export stops, its files are deleted, and the screen closes with "Locked chats can't
  be exported".

### Advanced chat privacy (intent question 3)

- **A linked device is told.** WhatsApp's protocol tells a linked device in four ways, all in the library the core
  uses (whatsapp-rust at `719f294`, the commit the fork pins). The core reads none of them today; the fork change
  reads all four:
  - **History sync** after linking: each chat's record carries `limitSharing` and its time (`waproto/src/whatsapp.proto`,
    `Conversation` fields 50 to 53). It marks chats that were limited before this device linked.
  - **A protocol message** of type `LIMIT_SHARING` (27) with a `limitSharing` field arrives when someone turns it on
    or off (same file, `ProtocolMessage`). It is the live change.
  - **Each message's context** carries `limitSharing` and `limitSharingV2` with the setting's time (same file,
    `ContextInfo` fields 13 and 14). It marks a chat whose history-sync record has not arrived yet, from the
    messages saved here.
  - **A group's details**, fetched and pushed, carry `limit_sharing_enabled` (`wacore/src/iq/groups.rs`,
    `is_limit_sharing_enabled`; `wacore/src/stanza/groups.rs`). It covers groups.
- **Which wins:** a chat is not limited until a source says it is. The latest signal received wins, and a
  history-sync record never overrides a later live signal (a protocol message, a message's context or the group's
  details). The mark is kept in the local database, so a restart keeps it.
- A limited chat's Export chat row is greyed out (see above). The core refuses an export or a count of it.
- **Turned on while its screen is open:** the export stops, its files are deleted, and the screen shows the Limited
  state.
- **Turned off:** the row comes back on as soon as the core hears of it.

### Accessibility (DESIGN §13)

- The two cards are a radio group: each reads its name, its file type and size, "Selected" or "Not selected".
- The progress card is a live region: TalkBack says "Export started", then at most one update every 10 seconds
  ("342 of 1,284 messages"), then "Export ready" or the state's words. The wavy bar has the same words as its
  description.
- Every button and row is at least 48 dp, works with a keyboard and switch access, and keeps its words at 200 %
  font size (the cards grow; nothing is cut).
- Item 29 sets the reduced-motion rule for the wavy bar; until it does, the bar uses DESIGN's motion tokens, which
  spec 038 also uses for its screens.

### Bridge (module 10)

What a caller sees; the plan says how.

- **Commands:** count a chat; start an export (chat, text or with media, the file name), which answers with the
  export's number; cancel the export; allow or refuse exports (the core's `SetChatExportAllowed`).
- **Events:** the counts (or why there are none: not ready, locked, limited, chat gone); progress (export number,
  messages done of N, attachments, missing); finished (export number, with the file's path and size and the final
  counts including missing, or the reason it failed: cancelled, replaced by a newer export, refused while locked,
  chat locked, chat limited, chat gone, not ready, out of space, other).
- **Chats** gain whether they are limited, next to item 23's locked mark, so rows can be greyed out without asking.
- **The fake core** does each of these, including an empty chat, a chat of 50,000 messages, attachments not
  downloaded, a file marked downloaded but gone, a slow export, cancel at any point, a second start during an
  export, out of space, failure, the app lock locking mid-export, the chat being locked, limited or deleted
  mid-export, and the first sync check not done.

### The fork change (intent questions 1, 3, 7, 8, 9; spec question 1)

One fork pull request, in the same fork pull request as the fork changes already agreed, and one move of the core's
pointer (TR-036). What it adds, as a caller sees it:

- **Starting on Android:** a command, in the core-only build, that starts an export of a chat into the export folder
  under a file name the app gives, with no dialog. The app names the export folder once when it starts the core; the
  command refuses a name with a path in it, and writes nowhere else. The desktop's folder rule (no folder inside
  ZapFast's data) stays for the desktop's command.
- **One export at a time:** each start gets a number that its events carry; a start while one runs cancels the
  running one, which finishes as "replaced by a newer export".
- **Counting:** a command that answers a chat's counts (above) from the local database, without reading the files.
- **Time zone:** the Android command takes the phone's time zone and writes the header and every line in it.
- **Not downloaded:** the Android command writes the header's lines 2 and 4 and reports the final missing count.
- **Limited chats:** the core keeps, for each chat in the local database, whether it is limited, from the four
  sources under "Advanced chat privacy", by the rule there; it passes the mark with the chat, and the Android command
  and the count refuse a limited chat. The local database's change is part of this fork change.
- **ZapFast desktop:** its behaviour stays as it is. Its export command, dialog, UTC format and header are
  unchanged, and it does not read the new limited mark, so it can still export a limited chat (spec question 1).

## What will not change

- **The core's export engine:** the read-only connection, oldest first, the line format, `_chat.txt` and `media/`,
  cancel within a second and no half-written file left behind (fork `src/archive/chat_export.rs`: the file is
  written to a temporary file and moved into place only when complete). Only the times, the header, the count and
  the start change.
- **Fetching:** nothing is fetched from WhatsApp, history or media, for an export (intent question 9).
- **Other Advanced chat privacy effects:** automatic media saving and every other screen behave as today in a
  limited chat. Items that want them use the core's new mark (see "Concerns").
- **The media folder and its file provider path** (spec 019): unchanged.
- **Permissions:** none added. Save to… and Share need none.
- **ZapFast desktop's export:** unchanged.
- **Channels:** never exported.

## Rules and edge cases

- **Not enough free space:** before a With media export starts, the screen compares the downloaded attachments'
  total plus 50 MB with the phone's free space (an assumption: 50 MB covers the text and the ZIP's own data for any
  chat the fake core's 50,000-message case models). A Text only export has no check before it starts. A write that
  runs out of space stops with the Not enough space state.
- **Failure of any other kind:** the Failed state. Nothing of the message's content, the chat's name or number goes
  into the log (F-SEC-8); the log gets the reason's kind and the counts.
- **Very long chats:** the export streams. The test case is 50,000 messages and 10 GB of attachments (an
  assumption, the largest chat expected on this phone); AC-15 checks it finishes.
- **Storage:** a With media export briefly needs up to the attachments' size again in the cache, and Save to…'s copy
  needs it once more where the owner saves it.
- **Attachments with the same name:** kept apart, as the core does today (fork `src/archive/chat_export.rs` puts a
  six-digit number before each).
- **Names:** accented, emoji, right-to-left and very long chat names are kept in the header as they are, and in the
  file name as "The file" says.
- **Deleted for everyone, edited, view-once:** written as the core writes them today ("This message was deleted",
  "[edited]"). View-once media is never in the ZIP, as the core never keeps it downloaded.
- **Rotation, a split window, dark and light:** the screen keeps its state; the export goes on.
- **Saving twice, sharing twice, or saving after sharing:** each works; the file stays until the rules above delete
  it.

## Alternatives considered

- **Fetch older history and media for the export:** out by intent question 9; it would send requests to WhatsApp
  and to the primary phone the owner did not ask for, and an export could take hours.
- **Let Save to… pick the place first and write there** (the desktop's way): a file descriptor for the picked place
  could be handed to the core, but that gives two ways to write, leaves a half-written file at the picked place when
  an export stops, and Share would still need a private copy. Writing to the private folder first gives both actions
  from one file, keeps the core away from Android's document picker, and is what TRD §7.9 describes. The cost is the
  extra storage under "Rules and edge cases".
- **A separate per-chat "allow export" switch in ZapFast:** WhatsApp's own per-chat switch is Advanced chat privacy,
  which this spec follows; the core's account-wide switch is the app lock (intent question 2).
- **A split button** (DESIGN §9 row 15): it would hide one of two equal actions behind a menu.
- **Refusing limited chats in ZapFast desktop too:** it changes the desktop's behaviour, which the intent keeps
  unchanged (spec question 1).
- **A notification for a running export:** the connection service's notification already keeps ZapFast running, and
  Start again is one tap (spec question 2).
- **Refusing a second export while one runs:** it needs a "busy" state on every screen that starts an export; the
  owner chose last start wins.

## Risks and limits

- **Shared files outlive ZapFast's control:** an app the owner shares with may keep a copy. That is the owner's
  choice when sharing; ZapFast removes only its own copy.
- **A late reader loses the file:** an app that reads the shared file later than an hour after the share, or after
  ZapFast restarts, finds it gone (intent question 10).
- **The limited mark can lag:** a chat turned limited while ZapFast was offline is marked when the next message,
  protocol message or group details arrive, and a chat whose history-sync record has not arrived is marked only
  from its saved messages. Until then, Export chat stays on. Saved messages are what any linked device already
  holds; the risk is a file made against the setting a participant turned on. Reading all four sources keeps the
  gap short.
- **The count is an estimate:** a file marked downloaded may be gone; the With media size is "about".
- **The app lock's delay cuts long background exports:** with the app lock on, an export cannot outlast the lock's
  delay in the background. The owner keeps ZapFast open for a long export.
- **One tap on the other card discards a running export:** for a long With media export this loses its progress
  (intent question 6).

## Acceptance criteria

| ID | When | Then | Checked by |
|---|---|---|---|
| AC-1 | A chat's overflow menu, contact info and group info, for an ordinary chat, an archived chat, the owner's own number and a group the owner has left | Export chat in each, as placed under "Where Export chat is offered"; none for a channel | Screen tests; walk-through |
| AC-2 | A locked chat (Locked chats folder open) | No Export chat row in any of the three places | Screen tests |
| AC-3 | A limited chat | The row greyed out with its line; TalkBack says "Disabled" | Screen tests |
| AC-4 | Opening the export screen | Counting, then the subtitle with N, Text only chosen and exporting at once | View model and screen tests |
| AC-5 | Text only finishes | Ready, ".txt · {size}", Share and Save to… on | View model and screen tests |
| AC-6 | Choosing With media during a text export, then Text only after the ZIP is ready | The text export stops; the ZIP starts with attachment counts; back on Text only its ready file shows without a new export; no event of the stopped export changes the screen | View model tests; fake core |
| AC-7 | Cancel during an export, then Start again | Stopped, no partial file; Start again begins a new export | View model tests; fake core |
| AC-8 | Back during an export: Keep exporting, then Stop | The dialog closes and the export goes on; Stop cancels, deletes and closes the screen | Screen tests |
| AC-9 | Save to…: saved, cancelled, failed, the file gone from the cache; the app lock while the picker is up | Saving then "Saved" and the file copied; nothing; "Couldn't save the file. Try again."; the Failed state; the app lock does not lock | Instrumented test with a fake picker; walk-through |
| AC-10 | Share; no app can receive it | The share sheet with one read-only file of the right type, and an app can read it; "No app on this phone can receive this file." | Instrumented test; walk-through |
| AC-11 | Closing after Save; after Share; going home with a file ready; ZapFast restarted; a new export of the same chat within the hour after a Share | The file deleted; kept, deleted an hour after the share; kept; the export folder empty; the shared file untouched | Unit tests of the clean-up with a fake clock; instrumented test |
| AC-12 | App lock locks during an export, during Saving, and after its delay in the background; then unlock | Each stops with no partial file; "The export stopped when ZapFast locked." with Start again | View model tests; fake core; walk-through |
| AC-13 | The chat is locked, deleted, or the device unlinked during an export | The screen closes; "Locked chats can't be exported"; "This chat is no longer on this device"; as Unlink does today | View model tests; fake core |
| AC-14 | The chat turns limited during an export, then not limited | The Limited state, everything off; later the row is on again | View model tests; fake core; core tests |
| AC-15 | A chat of 50,000 messages, 10 GB of attachments (fake core); a real chat of a few hundred messages | Progress moves and the export finishes without running out of memory; the real file opens in a text viewer and an archive app | Fake core test; walk-through |
| AC-16 | The file's header and lines; a ZIP with an attachment marked downloaded but gone | The header lines as written; times in the phone's zone; line 4 only in the ZIP and only when the count found gaps; the Ready state's missing count matches the "attachment unavailable" lines | Core tests; view model tests |
| AC-17 | File names with `/`, `:`, emoji, joined emoji, direction marks, leading dots, 300 bytes, no name | As "The file" says; never over 255 bytes | Unit tests |
| AC-18 | Free space short before a With media export; space running out during either kind | The Not enough space state; nothing left behind | View model tests; fake core |
| AC-19 | First sync check not done | The First sync state; Try again works once it is done | View model tests; fake core |
| AC-20 | An empty chat | The Empty chat state | Screen tests |
| AC-21 | TalkBack, 200 % font, keyboard | The cards read as "Accessibility" says; at most one progress update every 10 seconds | Screen tests; walk-through |
| AC-22 | Dark and light | With media chosen and exporting matches `screens/ExportChat-*.png` (DESIGN §13); Text only ready, Stopped, Limited and Empty chat have images of their own | Screenshot tests |
| AC-23 | The core: Android command, one export at a time, count, time zone, limited mark from each of the four sources and its order, refusals; ZapFast desktop's export | As "The fork change" says; the desktop's export tests still pass unchanged | Core tests in the fork |
| AC-24 | Hands-on runs (intent question 11) | Only the chat the owner names for the run is exported; saved only to a folder the owner picks and shared only to the app the owner says; every copy deleted by the tester at the end of the run; nothing from it in the repository, logs or screenshots | Walk-through record in build.md |
| AC-25 | Logs during every run above | No message text, names, numbers, JIDs or file names in the log (F-SEC-8) | Log check in the instrumented tests |
| AC-26 | Rotation and a split window during an export | The state is kept; the export goes on | Screen tests |
| AC-27 | A second chat's export started while one runs | The first stops as replaced; its screen, if under the new one, shows Stopped | View model tests; fake core |

## Concerns

- **PRD F-EXP-3** says "the chat's allow export setting"; intent questions 2 and 3 changed what it means. The PRD
  edit is the owner's (proposed wording under "The app lock").
- **TRD §7.9** already shows a path-based `ExportChat { chat, target }` command. What differs: the core refuses
  ZapFast's own folders and today starts exports only through the desktop dialog, so this spec adds the Android
  command and the export folder; and TRD deletes the cache file "after 1 h or on next start", while this spec also
  deletes it when the export screen closes, unless it was shared. The TRD edit is the owner's.
- **Item 28 (settings and diagnostics):** its intent leaves an allow-export setting to this item. There is no
  allow-export row: the app lock is F-EXP-3. Item 28's diagnostics share can follow this export folder's pattern
  (a folder of its own on the same file provider, emptied at start).
- **Other items and Advanced chat privacy:** WhatsApp's apps also stop automatic media saving in a limited chat.
  ZapFast does not (item 12's automatic downloads, item 13's saving). The new mark makes it possible; whether to do
  it belongs to those items, and is not asked here.
- **Spec 038's "leaves the screen"** lists the document picker among the screens ZapFast comes back from; this spec
  counts Android's "save a document" picker the same way. Item 23's plan should name it.

## Questions for the owner

1. **ZapFast desktop and limited chats.** The fork change marks limited chats and the Android export refuses them.
   ZapFast desktop (the core's own app) keeps exporting them, because the intent keeps the desktop unchanged.
   Recommendation: leave the desktop as it is.
   **Answer (owner, 2026-12-24):** yes.
2. **No notification for a running export.** An export going on while ZapFast is in the background shows no
   notification of its own. It lives as long as the connection service, which already has a notification (review
   correction: the question first said Android might end ZapFast). Recommendation: no notification; Start again is
   one tap.
   **Answer (owner, 2026-12-24):** yes.
3. **EGM review.** Run the repository's fresh-reader review of this spec before you accept it. Recommendation: yes,
   as for items 22 to 25.
   **Answer (owner, 2026-12-24):** yes. Review run; the owner said yes to every fix and to a second export stopping
   the first (2026-12-24).

## Revisions

- 2026-12-24 (owner, PR 127, plan question 3): the setting in each message's context is in `MessageContextInfo`
  fields 13 and 14 (`limit_sharing`, `limit_sharing_v2`; `waproto/src/whatsapp.proto` 5034, 5047-5048), not
  `ContextInfo` as "Advanced chat privacy" says. Behaviour is unchanged.
