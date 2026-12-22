# Spec: sharing into ZapFast, WhatsApp links and launcher shortcuts

**Status:** Draft
**Triage:** [TR-057](../../triage.md) · **Intent:** [intent.md](intent.md) · **Written:** 2026-12-22
**From:** [PRD §9.18](../../../PRD.md#918-android-system-integration-sys) F-SYS-2, F-SYS-3, F-SYS-4; [PRD §9.10](../../../PRD.md#910-groups-grp) F-GRP-5 (opening invite links); PRD §8 (deep links land on a conversation with Chats beneath); F-SEC-3 (locked chats never shortcuts); F-SEC-8 · [TRD §7.7](../../../TRD.md#77-share-target-and-deep-links-f-sys-23) · [DESIGN.md](../../design/DESIGN.md) §11 "ShareTarget", "InvitePreview", §12, §13 · [build order](../../README.md#build-order) item 15
**Modules:** [08 Notifications and system](../../system-review/08-notifications-and-system.md), [02 Chat list and organization](../../system-review/02-chat-list-and-organization.md), [03 Conversation and messaging](../../system-review/03-conversation-and-messaging.md), [04 Media, voice and expressions](../../system-review/04-media-voice-and-expressions.md), [05 Chat info, groups and contacts](../../system-review/05-chat-info-groups-and-contacts.md), [10 Platform](../../system-review/10-platform.md)
**EGM review:** not run

<!-- Status becomes: Accepted (owner, YYYY-MM-DD) | Superseded by change NNN.
     EGM review becomes the result line written by the egm-gate skill, or: skipped (role, YYYY-MM-DD): reason.
     It must be one of those two before the status is Accepted.
     Behaviour as a user or caller sees it. How to build it belongs in plan.md. -->

## Summary

ZapFast appears in Android's share sheet: the owner shares text, links, photos, videos or files from any app, ticks
one or more chats in a "Send to" sheet over that app, adds an optional message and sends, and the four top chats
also appear directly in the share sheet. A `wa.me`, `api.whatsapp.com/send` or `whatsapp://send` link opened with
ZapFast opens that chat with the link's text waiting in the composer, and a `chat.whatsapp.com` invite link shows the
group's preview with Join group. Long-pressing ZapFast's icon shows the same four chats as launcher shortcuts.

## Words used here

- **From [spec 019](../019-media-receive/spec.md#words-used-here):** the owner, the core, the fork, the archive, the
  bridge, the fake core, the primary phone, this device. **From [spec 018](../018-composer/spec.md#words-used-here):**
  a writable chat, the field, the draft. **From item 13's spec (change 028):** an item, the send preview, HD and
  standard quality, an upload bubble, its limits (30 items, 100 MB a file).
- **A share:** what another app hands ZapFast through Android's share sheet: text (often a link), one file, or
  several files, sometimes text and files together.
- **The sheet:** ZapFast's "Send to" sheet that opens over the app the owner shared from (DESIGN ShareTarget).
- **The shared app:** the app the owner shared from; it stays on screen behind the sheet.
- **The top chats:** the first four chats of the chat list, in its order (pinned first, then by last activity), of
  the chats it lists (it leaves out archived and locked chats, spec 015). Owner, intent questions 2 and 3.
- **A chat link:** `https://wa.me/<number>`, `https://api.whatsapp.com/send?phone=<number>` or
  `whatsapp://send?phone=<number>`, each with an optional `text=`; `http`, `www.` and upper case are taken too.
  **An invite link:** `https://chat.whatsapp.com/<code>` (also `http` and `www.`).
- **Linked:** onboarding is finished and this device is a companion of the owner's account (item 6).
  **Connected:** the core reports the link to WhatsApp as up (spec 006).
- **Spec question N** is a question at the end of this spec; **intent question N** is one in
  [intent.md](intent.md#open-questions).

## What will change

### ZapFast in Android's share sheet (F-SYS-2)

- **ZapFast is offered** when another app shares text, one file or several files of any type. It shows with its
  name and icon, as other apps do.
- **Direct Share** (owner, intent question 2): the top chats appear in the share sheet's row of people, each with its
  avatar (or the initials the chat list draws) and name. Tapping one opens the sheet with that chat already ticked.
  Android decides how many of them it shows and in what place; ZapFast offers at most four.

### The "Send to" sheet (DESIGN ShareTarget)

- **Look:** as DESIGN ShareTarget draws it: a bottom sheet over the shared app, with a handle; the title
  **"Send to"** and a search button; a card showing what is shared; the label **"Recent chats"** over the chat
  rows, each with its avatar, name and a checkbox; at the bottom, a pill field **"Add a message…"** and the round
  send button.
- **The card** shows:
  - for **text with a link**: the link's preview card as the composer fetches it (spec 018: title, address, picture
    when there is one), or the address alone until it arrives or when there is none;
  - for **text without a link**: its first three lines;
  - for **one photo or video**: its picture (a video's first frame, with its length), and the name if it has one;
  - for **one other file**: its type icon, name and size, as a document bubble (spec 019);
  - for **several files**: the first three pictures or icons side by side and a count, as **"3 photos, 1 video,
    2 files"**.
- **The chats:** every chat the chat list shows, in its order, that is writable. Chats that are not writable
  (spec 018) are left out, and so are the chats the chat list leaves out (archived, locked). A chat ticked through
  Direct Share shows first.
- **Search** opens a field in the title row; it narrows the rows to names that contain what is typed, ignoring case
  and accents. Ticks are kept while searching. Back or the close icon ends the search.
- **Ticking:** a tap anywhere on a row ticks or unticks it. At most **5 chats** at once (owner, spec question 2, 2026-12-22); a sixth
  tap leaves it unticked and a snackbar reads **"You can send to up to 5 chats"**.
- **The message field:** optional, one to six lines, as the composer's field (the markup the conversation draws, at
  most 65,536 characters). Text that the sharing app sends with its files (a title, a caption) is put in it, ready to
  edit.
- **Send** is available when at least one chat is ticked. It shows how many when more than one: the button's spoken
  label is "Send to 3 chats".
- **Close:** swiping the sheet down, back, or a tap above it closes it and returns to the shared app; nothing is sent.
  Nothing asks first: the shared app still holds what was shared.

### Sending a share

- **Text** (owner, spec question 1, 2026-12-22): each ticked chat gets one text message: the owner's message, a blank line, then
  the shared text; with no message, the shared text alone. Its link card goes with it, as when the composer sends a
  link (spec 018). It goes through the composer's outbox, so it is sent even while not connected, as typed text is.
- **Photos and videos** go as media, at **standard quality** (owner, intent question 4), with their location and
  camera details removed, as item 13 sends them. Other files go as documents with their original bytes. The
  owner's message is the first item's caption. Each ticked chat gets every item, as item 13's upload bubbles in
  that chat, one upload at a time across all chats.
- **Text and files together:** the files go as above and the text is in the message field (see "The message field").
- **The send preview for one chat** (owner, intent question 4): with exactly one chat ticked, a tap on the card of a
  photo or video share opens item 13's send preview for that chat with the shared items and the message as the first
  caption, where HD, crop and rotate, per-item captions and view once work as item 13 says. Sending from there sends
  as item 13 does; closing it returns to the sheet with nothing changed. With more than one chat ticked, or for text
  and documents, the card does nothing.
- **After send** (owner, intent question 5): the sheet closes and the shared app is back on screen, with a short
  message: **"Sent"** for text to one chat, **"Sent to 3 chats"** for text to several, **"Sending to Maya"** or
  **"Sending to 3 chats"** for files (their uploads go on in ZapFast, and each one shows in its chat with progress,
  cancel and retry, item 13).
- **Not connected with files:** send is unavailable and a line above the field reads **"Waiting for connection to
  send"** (as item 13's preview); it becomes available by itself once connected, and nothing sends without a tap.
  Text can always be sent.
- **Not linked:** the sheet shows only **"Link ZapFast to your account first"** and an **Open ZapFast** button,
  which opens the app at onboarding; nothing of the share is kept.

### WhatsApp chat links (F-SYS-3)

- **ZapFast is offered** for chat links. It does not become the default by itself: the owner picks ZapFast in
  Android's chooser, or sets it in Android's "Open by default" settings for ZapFast (see "Concerns").
- **Opening a chat link** opens ZapFast on its chat list (or brings it to the front) and then opens that chat, so
  back from the chat returns to the chat list (PRD §8).
  - When the archive already has a one-to-one chat with that number, it opens at once.
  - Otherwise ZapFast asks WhatsApp whether the number is on WhatsApp first. A snackbar reads **"Opening chat…"**
    while it waits. On WhatsApp: the chat opens, empty or with the history the core has, under the number WhatsApp
    answers with (which can differ in form from the link's). Not on WhatsApp: **"This number isn't on WhatsApp"**,
    and the chat list stays.
  - Not connected and no chat in the archive: **"Connect to open this chat"**, and the chat list stays.
  - The owner's own number opens the "You" chat.
- **The link's text** (`text=`) is put in the composer's field, not sent (TRD §7.7). If the chat already has a draft,
  the draft is kept and the link's text is dropped (owner, intent question 6). The field's text becomes the chat's
  draft as any typed text does (spec 018).
- **A link that names no number** (no digits, fewer than 6 or more than 15, another host): ZapFast opens on its
  chat list with **"This link doesn't open a chat"**.
- **Not linked:** ZapFast opens at onboarding, as from the launcher; the link is not kept.

### Invite links (F-GRP-5's links; owner, intent question 1)

- **ZapFast is offered** for invite links, as for chat links.
- **Opening one** opens ZapFast on its chat list with a sheet over it (DESIGN InvitePreview):
  - **While it looks the group up:** the sheet shows a loading indicator and **"Looking up the group…"**.
  - **Found:** the SoftBurst hero with the group icon in `tertiary`, the group's name, **"Group · 48 members"**,
    its description when it has one (up to six lines, then cut with "…"), and **Cancel** (outlined) and
    **Join group** (filled, wider). When admins approve new members, a line under the count reads **"An admin must
    approve new members"** and the button reads **Request to join**.
  - **Already a member** (the archive has that group and the owner is in it): the button reads **Open chat** and
    opens it.
  - **The core cannot look it up:** the sheet shows the core's words (for example **"This invite link is invalid or
    has been reset."**, **"This invite link has expired."**) and **Close**.
  - **Not connected:** **"Connect to see this group"** with **Try again**, which looks it up again once tapped.
- **Join group** joins the group (once: the button shows progress and takes no second tap). Joined: the sheet closes
  and the group's conversation opens over the chat list. Request sent: the sheet closes with **"Request sent. An
  admin must approve you."** Failed: the sheet stays with the core's words and the button available again.
- **Cancel**, back or swiping down closes the sheet; nothing is joined.
- **Not linked:** ZapFast opens at onboarding; the link is not kept.

### Launcher shortcuts (F-SYS-4)

- **Long-pressing ZapFast's icon** shows the top chats (at most four), each with its avatar (or initials) and name.
  Tapping one opens that chat with the chat list beneath it.
- **They follow the chat list:** when its first four change (a new message, a pin), the shortcuts change too, within
  a minute. They are the same shortcuts Direct Share shows (owner, intent question 2), kept so item 16 can use them
  for message notifications.
- **A shortcut the owner pinned to the home screen** stays there. Opening one whose chat is gone from the chat list
  (archived, left, deleted) opens the chat list with **"This chat isn't available"**.
- **Unlinking** (item 6) removes every shortcut and disables pinned ones, which then read "Link ZapFast first" when
  tapped (Android's own disabled-shortcut message).

### ZapFast not running

- A share, a link or a shortcut works when ZapFast is not running: it starts the connection service as opening the
  app does (change 006), so the chat list, the archive and the core are there when the sheet or the chat opens.

## What will not change

- **The chat list, the conversation and the composer** (items 7 to 13 and the overhaul): only the text a link puts in
  the field, and chats opened from outside, are new.
- **Item 13's send preview, quality rules, limits and uploads:** a share uses them as they are.
- **The core:** no fork change. It already reads chat links (`target::parse`), checks a number without saving a
  contact (`NewContact` with no name), creates a chat (`EnsureChat`) and previews and joins invites
  (`PreviewInvite`, `JoinInvite`); the bridge gains these commands and their events.
- **Permissions:** no new one. Receiving shares and links and publishing shortcuts need none.
- **Notifications** (item 16), **group screens and invite tools** (item 22), **forward** (item 11), **new chat by
  number** (item 21), **locked chats** (item 23).

## Rules and edge cases

- **Limits** (item 13): at most 30 files in one share, at most 100 MB a file after shrinking. More than 30 keeps the
  first 30 with **"You can send up to 30 at a time"**; a file over 100 MB is left out with **"Files over 100 MB can't
  be sent yet"**; a share left with nothing shows **"Nothing to send"** and only the close action.
- **Text over 65,536 characters** (with the message): send is unavailable and a line reads **"Too long to send"**.
- **Unreadable files** (the sharing app took its permission back, a cloud file that does not download): the sheet
  copies every file before it closes; one it cannot read is left out with **"Couldn't read 1 file"**.
- **A share with nothing ZapFast can use** (no text, no readable file): the sheet shows **"Nothing to send"** and
  closes on any tap.
- **A second share while the sheet is open** replaces it; nothing of the first is sent.
- **Sharing from ZapFast itself** (item 13's Share) works like any other app.
- **Names:** accented, very long, right to left and emoji names are searched and shown as the chat list shows them.
- **Group chats:** a share to a group sends like text or media from the composer; a group where only admins send,
  and the owner is not one, is not listed.
- **Several links at once** (opened quickly one after another): the last one wins; an earlier number check that
  answers late opens nothing.
- **A chat link while a conversation is open:** the linked chat opens over the chat list, replacing the open
  conversation in the back stack, as opening another chat from the list does.
- **Unlinking while the sheet or an invite sheet is open:** it closes and nothing is sent or joined.
- **Rotation, dark and light, right to left, TalkBack, reduced motion, large text (200 %):** the sheet and the invite
  sheet work in each; every control has a spoken label ("Search chats", "Maya Rodriguez, not selected", "Send to 2
  chats", "Join group"); under reduced motion the sheets appear without movement.
- **Logs** never hold shared text, file names, paths, chat names, numbers from links or invite codes (F-SEC-8).

## Alternatives considered

- **Sending a link's text by itself:** a link could send a message in the owner's name without a tap; TRD §7.7 and
  the owner keep it in the field.
- **Joining from the link without a preview:** a tap on a link would add the owner's number to a stranger's group;
  the preview and a Join tap stop that.
- **Opening the app full screen for a share:** the owner would lose their place in the shared app; the mock and PRD
  D-25 keep a sheet over it (owner, intent question 5).
- **Following item 13's remembered HD switch for shares:** the owner chose standard quality for the simple sheet,
  with the one-chat send preview for HD (intent question 4).
- **Direct Share from every chat:** Android shows only a few, and more shortcuts cost battery to keep current; the
  same four as the launcher keep one list (intent question 2).

## Risks and limits

- **Sending to the wrong chat:** every chat is ticked by hand (or by its Direct Share tap), and the button says how
  many; text goes at once and cannot be taken back here (message delete is item 11).
- **Joining reveals the owner's number** to the group's members: only the Join group tap joins; hands-on joins only
  in the test group the owner makes (intent question 7).
- **The official WhatsApp app on the same phone** may open `wa.me` and invite links itself, because Android gives a
  verified app the links first (see "Concerns").
- **Uploads lost when ZapFast is stopped** (item 13): a share's files still uploading when ZapFast is swiped away are
  lost; their chats show nothing of them.
- **Shortcuts show chat names** on the launcher and in the share sheet; locked chats (item 23) never appear, and
  item 23 removes a chat's shortcuts when it is locked.

## Acceptance criteria

| ID | When | Then | Checked by |
|---|---|---|---|
| AC-1 | Another app shares text, one image, one PDF, and several mixed files | ZapFast is offered for each | Instrumented test (manifest resolution); hands-on |
| AC-2 | The sheet opens for each kind of share, in light and dark | It matches DESIGN ShareTarget: title, search, the card as "The card" lists, "Recent chats", rows, field, send | Screenshot tests; UI test on the fake core |
| AC-3 | The chat list holds writable, not writable, archived and pinned chats | The sheet lists the writable ones in the chat list's order; the others are not there | View model test on the fake core |
| AC-4 | Search with case and accent differences; tick while searching; end the search | Rows narrow as typed; ticks are kept | View model test; UI test |
| AC-5 | Tick 1 to 6 chats | Send appears at 1, its label counts; the sixth is refused with its snackbar | View model test |
| AC-6 | Send text with and without a message to 2 chats, connected and not | Each chat gets one message: message, blank line, shared text, with its link card; sent offline through the outbox; "Sent to 2 chats" | Repository test on the fake core; hands-on in "You" |
| AC-7 | Send 3 photos and a PDF with a message to 2 chats | Each chat gets the 4 items as upload bubbles, the first with the caption; photos at standard quality without location; "Sending to 2 chats" | Repository test on the fake core; hands-on in "You" and the named contact chat |
| AC-8 | Files share while not connected; then connect | Send is unavailable with "Waiting for connection to send"; available once connected; nothing sends by itself | UI test on the fake core |
| AC-9 | One chat ticked, a tap on a photo share's card; send from the preview; close it | Item 13's preview opens with the items and the message; sending sends as item 13; closing returns to the sheet unchanged | UI test |
| AC-10 | Over 30 files, one over 100 MB, an unreadable one, a share with nothing usable | The snackbars and lines in "Rules and edge cases" show; only what is sendable is kept | View model tests |
| AC-11 | Close the sheet each way; a second share arrives while it is open | Nothing is sent; the second replaces the first | UI test |
| AC-12 | Share while not linked | The sheet shows "Link ZapFast to your account first" and Open ZapFast, which opens onboarding | UI test |
| AC-13 | A Direct Share target is tapped | The sheet opens with that chat ticked and first | Instrumented test; hands-on |
| AC-14 | Each chat-link form, with and without `text=`, upper case, `http`, `www.` | The parsed number and text are as the core's `target::parse` gives them | Unit tests through the bridge on sample links |
| AC-15 | A chat link to a chat in the archive; to a number on WhatsApp not in it; not on WhatsApp; while not connected; to the owner's number | Opens at once; checks then opens; "This number isn't on WhatsApp"; "Connect to open this chat"; the "You" chat. Back returns to the chat list each time | View model tests on the fake core; hands-on with "You" and the named contact |
| AC-16 | A link with text to a chat with no draft, and to a chat with a draft | The field holds the link's text, unsent; the draft is kept and the text dropped | View model test |
| AC-17 | Links naming no chat | "This link doesn't open a chat" on the chat list | Unit test; UI test |
| AC-18 | An invite link: looking up, found, with approval, already a member, invalid, expired, not connected | The invite sheet shows each state with the words and buttons above, in light and dark | Screenshot tests; view model tests on the fake core |
| AC-19 | Join group: joined, request sent, failed; Cancel | Joined opens the group's conversation; request shows its snackbar; failure keeps the sheet with the core's words; Cancel joins nothing; two taps join once | View model tests; hands-on with the owner's test group |
| AC-20 | The chat list's first four change; a pinned chat is moved up | Long-press on the icon shows the new four within a minute, in order; Direct Share shows the same | Unit test of the shortcut list; hands-on on the launcher |
| AC-21 | A pinned shortcut to an archived chat; unlink | "This chat isn't available" on the chat list; after unlink no shortcuts, pinned ones disabled | Instrumented test; hands-on |
| AC-22 | A share, a link and a shortcut while ZapFast is not running | Each works, with the connection service started | Instrumented test; hands-on |
| AC-23 | TalkBack, reduced motion, right to left, 200 % text, rotation | Spoken labels as listed; no movement under reduced motion; layouts hold | Screenshot tests (RTL, large text); hands-on with TalkBack |
| AC-24 | Logs during a share, a chat link and an invite | No shared text, file name, path, chat name, number or invite code | Unit tests of `toString`s; logcat on the phone |

## Concerns

- **The official WhatsApp app on the same phone.** On Android 12 and later, `https` links go to the app that has
  verified the domain, and the official WhatsApp app verifies `wa.me` and `chat.whatsapp.com`; ZapFast cannot verify
  domains that are not its own. So where the official app is installed, those links open it, and ZapFast gets them
  only after the owner turns off "Open supported links" for WhatsApp, or adds the links to ZapFast in Android's "Open
  by default" settings. `whatsapp://send` links still offer a choice. The spec does not try to work around this; the
  build adds a short how-to for that setting to the docs (owner, spec question 3, 2026-12-22).
- **DESIGN InvitePreview** draws the group's picture and a row "Tom Becker and 2 others you know are members". The
  core's invite preview gives neither (name, description, member count and approval only), so the sheet shows the
  group icon in the hero and no such row; DESIGN §11 gets a line saying so in this change, and the screenshots differ
  from the mock there on purpose (DESIGN §13).
- **DESIGN ShareTarget** has no line for "Waiting for connection to send", "Too long to send" or the not-linked state;
  they follow item 13's preview and are drawn in the sheet's style.
- **The plan waits for item 13.** Sending shared files uses item 13's commands, copies and uploads, which are planned
  in change 028; this change's plan is written once item 13's plan is agreed, and builds after item 13 merges
  (intent, "Constraints").
- **"Sending to…" for files** departs slightly from the "Sent" the owner chose (intent question 5): files are still
  uploading when the sheet closes, so "Sent" would claim more than is true; text says "Sent".

## Questions for the owner

1. **Shared text and your message.** When you share a link and add a message, send one message with your words, a
   blank line, then the link (with its preview card)? Or put the shared text into the message field for you to edit
   before sending? Recommendation: one message, your words first, as the mock's empty field suggests.
   **Answer (owner, 2026-12-22):** one message, your words first, as recommended.
2. **How many chats at once.** At most 5 chats in one share, as WhatsApp's own apps allow when forwarding? Or more?
   Recommendation: 5; more looks like bulk sending to WhatsApp.
   **Answer (owner, 2026-12-22):** at most 5.
3. **Links and the official app.** On the phone where the official WhatsApp app also runs, Android will open
   `wa.me` and invite links in it, unless you change Android's "Open by default" settings once. Is relying on that
   setting fine, with a short how-to in the docs and no in-app prompt? Recommendation: yes.
   **Answer (owner, 2026-12-22):** yes, with a how-to in the docs.
4. **EGM review of this spec.** EGM is not installed in this cloud session. Install it here for this session only and
   run it before you accept the spec (as for item 13), run it from your own Claude Code session on this branch, or
   skip it? Recommendation: install it here and run it.
   **Answer (owner, 2026-12-22):** install it in this session only and run it.

## Revisions

- 2026-12-22: the owner's answers to the four questions recorded ("Proceed with recommendations").
