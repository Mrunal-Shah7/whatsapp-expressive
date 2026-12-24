# Intent: chat export

**Status:** Accepted (owner, 2026-12-24)
**Triage:** [TR-071](../../triage.md) · **Raised by:** Owner · **Written:** 2026-12-24 by Claude, with the owner
**From:** [PRD §9.16](../../../PRD.md#916-chat-export-exp) F-EXP-1, F-EXP-2, F-EXP-3;
[PRD §11.4](../../../PRD.md#114-chat-info-contact-or-group); TRD §7.9 (marked **[VERIFY@M7]**); DESIGN §11
"ExportChat", `screens/ExportChat-*.png`, §9 (the wavy progress indicator; a split button named as a candidate)
**Build order:** 27

<!-- Status becomes: Accepted (owner, YYYY-MM-DD) | Rejected (owner, date): reason | Superseded by change NNN.
     Why and for whom. No solution design, no file names. -->

## Problem

ZapFast cannot export a chat. Nothing in the app offers it, and the bridge lists every export command and event as
not exposed (`rust/zapfast-ffi/src/map.rs:121-125`, `:477-478`). To keep a copy of a conversation, as a file to
read, back up or hand to someone, the owner has to pick up the primary phone.

What the core does today (the fork at the submodule's commit f3e6f0b):

- **Writing the export.** It streams one chat from a separate, read-only connection to the archive, oldest message
  first, into a text transcript, or into a ZIP that holds the transcript as `_chat.txt` and each attachment under
  `media/` (`core/zapfast/src/archive/chat_export.rs`). Each line reads `24/12/2026, 09:15:02 - Name: text`, with
  `[edited]` after edited messages and a line for each attachment ("file attached", "attachment omitted" in a text
  export, or "attachment unavailable" when the file was never downloaded). Polls, locations, contact cards and
  documents are written as readable text. Messages that arrive after the export starts are left out.
- **Only what is saved here.** The header says so: "Only locally saved messages are included. No history or
  attachments were downloaded for this export." Nothing is fetched from WhatsApp for an export.
- **Times are UTC**, and the header says so. The owner reads chats in India time.
- **Progress and cancel.** While it runs, the core reports how many messages, attached files and missing files it
  has handled (`ChatExportProgress`, `Counts`), and `CancelChatExport` stops it within about a second, leaving no
  half-written file (`core/zapfast/src/backend/worker/chat_export.rs:31-56`).
- **Refusals.** It refuses a locked chat, and any chat while the locked-chat state is not yet known after linking
  (`chat_export.rs:69-91`; `archive/chat_export.rs:46`).
- **Starting an export is desktop-only.** `ExportChat` exists only in the desktop build, because it opens the
  desktop's save dialog first (`core/zapfast/src/backend.rs:260-265`, `#[cfg(feature = "desktop")]`). The Android
  build has no way to start one. This answers TRD §7.9's **[VERIFY@M7]**: the target is chosen only through the
  desktop dialog.
- **Where the file may go.** The core refuses any folder inside ZapFast's own data or cache
  (`chat_export.rs:174-186`). TRD §7.9 plans to write the file in the app's cache first and then save or share it,
  so the core as it is would refuse that folder.
- **"Allow export."** `SetChatExportAllowed` is not a setting of each chat. It is one on and off switch for the whole
  account, and turning it off also stops a running export (`backend/worker.rs:7806-7811`). The desktop app turns it
  off while its own app lock is locked (`core/zapfast/src/app.rs:7109-7117`). PRD F-EXP-3 reads it as "the chat's
  'allow export' setting" (question 2).
- **Not known:** whether the core is told when someone in a chat turns on WhatsApp's own "Advanced chat privacy",
  which stops the chat from being exported in WhatsApp's apps. Nothing in the core reads it today (question 3).

The PRD's words:

> **F-EXP-1** (P1): Export a chat's locally saved history as **text** or a **ZIP with downloaded attachments** (core
> `ExportChat`), with a progress indicator (wavy linear) and cancel.
>
> **F-EXP-2** (P1): Save the output via the Storage Access Framework (user picks the location), or share it via the
> share sheet.
>
> **F-EXP-3** (P1): Honor the chat's "allow export" setting (core `SetChatExportAllowed`).

DESIGN's ExportChat: the title "Export chat" with the chat's name and how many messages are saved on this device;
two cards to pick from, "Text only" (`.txt` and its size) and "With media" (`.zip` and its size); the note "Only
media already downloaded is included."; a progress card with "Exporting…", Cancel, the wavy bar and "342 of 1,284
messages · 96 attachments"; and Share and Save to… at the bottom, off until the export is finished.

## Proposed outcome

- **Reaching it.** "Export chat" in the conversation's menu, in contact info and in group info (question 5). It
  opens the Export chat screen for that chat.
- **Choosing.** Text only or With media, each showing its size, under a line saying how many messages are saved on
  this device (questions 6 and 7).
- **Exporting.** The wavy progress bar with messages and attachments counted, and Cancel, which stops it and leaves
  nothing behind.
- **Saving or sharing.** When it is finished, Save to… opens Android's file picker so the owner chooses the folder and
  name, and Share opens Android's share sheet. The file is named after the chat, for example "ZapFast chat with
  Weekend hiking crew.zip" (question 8).
- **What is in it.** Every message saved on this device, in the phone's own time, with the attachments already
  downloaded when With media is chosen; what was never downloaded is listed, not fetched (questions 8 and 9).
- **What is refused.** A locked chat, and any export while ZapFast's app lock is locked (questions 2 and 4).

The owner would notice it the first time they keep or send a chat's history from ZapFast instead of the phone.

## Affected users and systems

- **Users:** the owner, on the OnePlus Nord CE 4 and the Moto, keeping or passing on a copy of a chat.
- **Modules:** [05 Chat info, groups and contacts](../../system-review/05-chat-info-groups-and-contacts.md) (the
  Export chat screen, the rows in contact and group info), [03 Conversation and
  messaging](../../system-review/03-conversation-and-messaging.md) (the menu entry),
  [09 Settings, privacy and security](../../system-review/09-settings-privacy-and-security.md) (the app lock and
  locked chats stop exports), [10 Platform](../../system-review/10-platform.md) (the bridge's commands and events,
  the fork change, the temporary file and the file sharing it needs).
- **Outside systems:** none of WhatsApp's: an export reads only what is already saved here, and sends nothing to
  WhatsApp. The file leaves ZapFast only where the owner saves or shares it: a folder they pick, or the app they
  pick in the share sheet.

## Constraints

- **Documents now, build later** (owner, 2026-12-22): only the intent, spec and plan are written now. The plan's
  part 1 (the fork change, the bridge and the data side, no screens) follows the spec; part 2 (the screen) waits for
  the overhaul steps it uses (step 3a, TR-052, change 025, for the conversation's top bar and its menu; step 2a,
  change 023, for the M3E buttons and the wavy bar) and for the screens it hangs from (items 18, 21 and 22). It is
  built in the owner's own Claude Code session, after the overhaul.
- **Work it meets** (checked 2026-12-24 on `main` and the open pull requests):
  - **Item 18** (TR-060, plan part 1 agreed) gives the conversation's top bar its overflow menu, and later items add
    rows to it. Export chat is one such row.
  - **Item 21** (TR-063, plan part 1 agreed) builds contact info and leaves the Export chat row to this item
    (spec 036).
  - **Item 22** (TR-065, spec in PR 99) builds group info and leaves Export chat to this item.
  - **Item 23** (TR-066, spec in PR 97) builds the app lock and locked chats. This item ties exports to both
    (questions 2 and 4); whichever item is built first carries the switch across the bridge.
  - **Item 24** (TR-067): channels are not offered for export (question 5).
  - **Items 12 to 14, 19 and 20**: the export writes their kinds as the core already does, whether or not the app
    can show them yet.
  - **Item 28** (written in parallel): Storage and data; nothing in common beyond the temporary file being cleared.
- **Fork change, and its order.** Questions 1, 7 and 8 need one fork change: start an export on the Android build
  without the desktop dialog, write it to a place ZapFast owns, give a quick count and size before it starts, and
  write times in the phone's time zone. It goes in one fork pull request, and the core's pointer moves once
  (CLAUDE.md "Bundle core changes"). Items 16, 20, 21 and others already have fork changes to the same core files;
  this item's goes after those already agreed, and the plan names the exact order. The desktop app keeps today's
  behaviour.
- **The real account.** Exporting reads only; nothing is sent to WhatsApp. But the file holds real messages, so
  hands-on runs export only a chat the owner names, save or share it only where the owner says, and delete it after
  (question 11). CI and screenshot tests use `FakeCoreBridge` and DESIGN §12 sample data only (the mock's "Weekend
  hiking crew").
- **No new permission.** Save to… uses Android's file picker and Share uses the share sheet; neither needs a storage
  permission.
- **What must not change:** the desktop app's export; the archive (an export only reads it); locked chats stay
  unexportable.
- Exported text, chat names and file names never go into logs, fixtures, screenshots or commits (PRD F-SEC-8).

## Open questions

For the owner, in one message. Each has a recommendation.

1. **Starting an export on Android.** The core starts an export only through the desktop's save dialog, and refuses
   to write inside ZapFast's own folders, where TRD §7.9 wants the file first. Add a fork change so the Android build
   starts an export that writes to a private export folder of ZapFast's own, from which the app then saves or shares
   it? Recommendation: yes, as this item's fork change; the desktop app keeps its dialog.
   **Answer (owner, 2026-12-24):** yes.
2. **What "allow export" means (F-EXP-3).** The core's switch is not a setting of each chat: it is one on and off
   switch, and the desktop app turns it off while its app lock is locked. Use it the same way here: no export can
   start, and a running one stops, while ZapFast's app lock (item 23) is locked. F-EXP-3 would then read "Exports are
   refused, and a running export stops, while the app lock is locked; locked chats are never exported." The PRD
   wording is yours to change. Recommendation: yes.
   **Answer (owner, 2026-12-24):** yes.
3. **WhatsApp's "Advanced chat privacy".** In WhatsApp's own apps, anyone in a chat can turn it on, and then nobody
   can export that chat. The core does not read it. Have the spec check whether a linked device is told about it, and
   if it is, honour it: Export chat shown greyed out with "Someone in this chat turned on Advanced chat privacy"? If a
   linked device is not told, ZapFast cannot know, and the spec says so. Recommendation: yes.
   **Answer (owner, 2026-12-24):** yes.
4. **Locked chats.** The core never exports a locked chat. Leave Export chat out of a locked chat's menu and info,
   so the chat has to be unlocked first? Recommendation: yes.
   **Answer (owner, 2026-12-24):** yes.
5. **Where Export chat is offered.** In the conversation's menu (item 18's), in contact info (item 21) and in group
   info (item 22), for chats and groups, archived or not, but not for channels? Recommendation: yes, all three; no
   channels.
   **Answer (owner, 2026-12-24):** yes.
6. **How an export starts.** DESIGN has no Export button: the two cards, then the progress card, then Share and
   Save to…. The screen opens with Text only chosen and starts preparing it at once (it is quick); tapping With media
   stops that and prepares the ZIP instead, and tapping Text only goes back. Share and Save to… turn on when the
   chosen one is ready. Recommendation: yes.
   **Answer (owner, 2026-12-24):** yes.
7. **Counts and sizes.** DESIGN shows how many messages are saved, each card's size, and "342 of 1,284 messages · 96
   attachments" while it runs. The core gives counts only as it goes, with no total and no size beforehand. In the
   same fork change, add a quick count before the export starts: messages saved, attachments downloaded and their
   total size. The With media card shows that size, and Text only its size once prepared. Recommendation: yes.
   **Answer (owner, 2026-12-24):** yes.
8. **What the file looks like.** Keep the core's format (one line per message, `_chat.txt` and `media/` in the ZIP),
   but write times in the phone's own time zone and name it in the header, instead of UTC; and name the file
   "ZapFast chat with <chat name>.txt" or ".zip", which the owner can change in Save to…. Recommendation: yes.
   **Answer (owner, 2026-12-24):** yes.
9. **Missing history and media.** Export only what is saved here, never fetching history or media for it, as the
   core does now. The note "Only media already downloaded is included." stays, and when a ZIP finishes with gaps, a
   line says how many attachments were not downloaded. Recommendation: yes.
   **Answer (owner, 2026-12-24):** yes.
10. **The temporary file and leaving the screen.** The export is written in ZapFast's private folder. It is deleted
    when the owner leaves the screen after Save to…, kept up to an hour after Share (the other app may read it
    later), and cleared at the next start in any case (TRD §7.9). Back during an export asks "Stop the export?".
    Recommendation: yes.
    **Answer (owner, 2026-12-24):** yes.
11. **Hands-on runs.** Recommendation: export only the chat the owner names for the run; save it only to a folder
    the owner picks and share it only to an app of the owner's (for example Files); delete every exported file after
    the run; no exported text, chat name or file in screenshots or the repository.
    **Answer (owner, 2026-12-24):** yes.

## Revisions

- 2026-12-24: the owner's answers recorded under each question (yes to every recommendation, the fork
  change included).
- 2026-12-24: accepted by the owner.
