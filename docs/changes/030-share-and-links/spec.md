# Spec: sharing into ZapFast, WhatsApp links and launcher shortcuts

**Status:** Accepted (owner, 2026-12-22)
**Triage:** [TR-057](../../triage.md) · **Intent:** [intent.md](intent.md) · **Written:** 2026-12-22
**From:** [PRD §9.18](../../../PRD.md#918-android-system-integration-sys) F-SYS-2, F-SYS-3, F-SYS-4; [PRD §9.10](../../../PRD.md#910-groups-grp) F-GRP-5 (opening invite links); [PRD §8](../../../PRD.md#8-information-architecture-and-navigation) (deep links land on a conversation with Chats beneath); PRD §9.15 F-SEC-2, F-SEC-3, F-SEC-8 · [TRD §7.7](../../../TRD.md#77-share-target-and-deep-links-f-sys-23) · [DESIGN.md](../../design/DESIGN.md) §11 "ShareTarget", "InvitePreview", "Forward", §12, §13 · [build order](../../README.md#build-order) item 15
**Modules:** [08 Notifications and system](../../system-review/08-notifications-and-system.md), [02 Chat list and organization](../../system-review/02-chat-list-and-organization.md), [03 Conversation and messaging](../../system-review/03-conversation-and-messaging.md), [04 Media, voice and expressions](../../system-review/04-media-voice-and-expressions.md), [05 Chat info, groups and contacts](../../system-review/05-chat-info-groups-and-contacts.md), [10 Platform](../../system-review/10-platform.md)
**EGM review:** spec 2026-12-22: 0 blocker, 22 major, 24 nit (consolidated from 7 reviewers); 33 fixed, 0 contested, 1 escalated, 12 declined

<!-- Status becomes: Accepted (owner, YYYY-MM-DD) | Superseded by change NNN.
     EGM review becomes the result line written by the egm-gate skill, or: skipped (role, YYYY-MM-DD): reason.
     It must be one of those two before the status is Accepted.
     Behaviour as a user or caller sees it. How to build it belongs in plan.md. -->

## Summary

ZapFast appears in Android's share sheet. The owner shares text, links, photos, videos or files from any app, ticks
up to five chats in a "Send to" sheet over that app, adds an optional message and sends; the top chats are also
offered in the share sheet's row of people. A `wa.me`, `api.whatsapp.com/send` or `whatsapp://send` link opened
with ZapFast opens that chat with the link's text waiting in the composer, and a `chat.whatsapp.com` invite link
shows the group's preview with Join group. Long-pressing ZapFast's icon shows the top chats as launcher shortcuts.

## Words used here

- **From [spec 019](../019-media-receive/spec.md#words-used-here):** the owner, the core, the fork, the archive, the
  bridge, the fake core, the primary phone, this device. **From [spec 018](../018-composer/spec.md#words-used-here):**
  a writable chat, the field, the draft. **From item 13's spec ([change 028](../028-media-send/spec.md#words-used-here), accepted 2026-12-22):** an item,
  the send preview, HD and standard quality, an upload bubble, item 13's limits. **The owner** is also the person
  whose decisions are cited as "(owner, …)".
- **Build-order items** named here are rows of [the build order](../../README.md#build-order): item 6 onboarding and
  unlink, item 11 message actions (forward), item 13 media send, item 16 notifications, item 18 search, item 21
  contacts and new chat, item 22 groups, item 23 privacy and security (app lock, locked chats). **The overhaul** is
  [change 020](../020-expressive-overhaul/spec.md)'s steps.
- **A share:** what another app hands ZapFast through Android's share sheet: text (often a link), one file, or
  several files, sometimes text and files together.
- **The sheet:** ZapFast's "Send to" sheet that opens over the source app (DESIGN ShareTarget).
  **The invite sheet:** the group preview that opens over the chat list for an invite link (DESIGN InvitePreview).
- **The source app:** the app the owner shared from; it stays on screen behind the sheet.
- **The top chats:** the first four chats the chat list shows under All, in its order (pinned first, then by last
  activity; archived and locked chats are not shown, [spec 015](../015-chat-list/spec.md)). Owner, intent
  questions 2 and 3.
- **The "You" chat:** the owner's chat with their own number.
- **A chat link:** `https://wa.me/<number>`, `https://api.whatsapp.com/send?phone=<number>` or
  `whatsapp://send?phone=<number>`, each with an optional `text=`. Which forms name a chat is the core's
  `target::parse` (the forms here are examples). **An invite link:** `https://chat.whatsapp.com/<code>`, also with
  `http` and `www.`.
- **Linked:** onboarding is finished and this device is a companion of the owner's account (item 6).
  **Connected:** the core reports the link to WhatsApp as up. **The connection service** is the foreground service
  that owns the core while ZapFast runs (change 006).
- **Spec question N** is a question at the end of this spec; **intent question N** is one in
  [intent.md](intent.md#open-questions).

## What will change

### ZapFast in Android's share sheet (F-SYS-2)

- **ZapFast is offered** when another app shares text, one file or several files of any type. It shows with its
  name and icon, as other apps do.
- **Direct Share** (owner, intent question 2): the top chats that are writable appear in the share sheet's row of
  people, each with its avatar (or the initials the chat list draws) and name. A top chat that is not writable
  (for example a group where only admins send) stays a launcher shortcut but is not offered here. Tapping one opens
  the sheet with that chat already ticked. Android decides how many it shows and where.

### The "Send to" sheet (DESIGN ShareTarget)

- **Look:** as DESIGN ShareTarget draws it: a bottom sheet over the source app, with a handle; the title
  **"Send to"** and a search button; a card showing what is shared; the label **"Recent chats"** over the chat
  rows, each with its avatar, name and a checkbox; at the bottom, a pill field **"Add a message…"** and the round
  send button.
- **The card** shows:
  - for **text with a link**: the link's preview card as the composer fetches it (spec 018: title, address, picture
    when there is one), or the address alone until it arrives or when there is none;
  - for **text without a link**: its first three lines;
  - for **one photo or video**: its picture (a video's first frame, with its length);
  - for **one other file**: its type icon, name and size, as a document bubble (spec 019);
  - for **several files**: the first three pictures or icons side by side and a count, as **"3 photos, 1 video,
    2 files"**.
- **Reading the files:** ZapFast reads every shared file into its own copy as soon as the share arrives, because the
  source app's permission can end when the sheet closes. While it reads, the card shows **"Reading files…"** and
  send waits. A file it cannot read, and a file that points into ZapFast's own private storage, are left out with
  **"Couldn't read 1 file"**. Item 13's limits apply as item 13 applies them; a share over its count keeps the first
  ones with item 13's message. Closing the sheet without sending deletes the copies.
- **The chats, search and the cap** are the same chat picker as forward's (DESIGN Forward, item 11): every writable
  chat the chat list shows under All, in its order, with the chats it leaves out left out; a search field in the
  title row that narrows rows to names containing what is typed, ignoring case and accents (the same matching item
  18 uses); ticks kept while searching; and at most **5 chats** (owner, spec question 2). A sixth row stays unticked
  and **"You can send to up to 5 chats"** shows. Whichever of item 11 and this item is built first builds the picker;
  the other reuses it. What differs here: a chat ticked through Direct Share shows first, and the sheet has the
  message field.
- **The message field:** optional, one to six lines, as the composer's field (the markup the conversation draws, at
  most 65,536 characters). Text that the source app sends with its files (a title, a caption) is put in it, ready to
  edit.
- **Send** is available when at least one chat is ticked and the files are read. With more than one chat it shows the
  count on the button, **"Send · 3"**, and its spoken label is "Send to 3 chats".
- **While ZapFast starts** (it was not running): the rows show as loading and send waits. If ZapFast cannot start
  its core, the sheet shows **"ZapFast couldn't start"** and **Open ZapFast**.
- **Close:** swiping the sheet down, back, or a tap above it closes it and returns to the source app; nothing is sent,
  and nothing asks first.

### Sending a share

- **Text** (owner, spec question 1): each ticked chat gets one text message: the owner's message, a blank line, then
  the shared text; with no message, the shared text alone. Its link card goes with it, as when the composer sends a
  link (spec 018). It joins the composer's outbox, so it can be sent while not connected and goes once connected,
  as typed text does.
- **Photos and videos** go as media, at **standard quality** (owner, intent question 4), with their location and
  camera details removed, as item 13 sends them. Other files go as documents with their original bytes. The
  owner's message is the first item's caption.
- **Several chats:** each ticked chat gets the same items, as item 13's upload bubbles in that chat. Uploads run one
  at a time across the whole app, a share's after any already waiting.
- **Text and files together:** the files go as above and the text is in the message field (see "The message field").
- **The send preview for one chat** (owner, intent question 4): with exactly one chat ticked and every item a photo or
  video, a tap on the card opens item 13's send preview with the shared items and the message as the first caption,
  where HD, crop and rotate, per-item captions and view once work as item 13 says. Opened from the sheet, it differs
  from item 13's in four ways: the chat's draft and reply are not used or changed; the Add tile is hidden; closing it
  returns to the sheet with its edits kept and asks nothing; sending from it closes it and the sheet together. In
  every other case the card does nothing.
- **After send** (owner, intent question 5; spec question 5): the sheet closes, the source app is back on screen,
  and a short Android message (a toast) shows **"Sent"**, or **"Sent to 3 chats"**, for text and files, connected
  or not (owner, spec question 5). Files go on uploading in ZapFast, each in its chat with progress, cancel and retry (item 13), and anything shared while not
  connected goes once ZapFast connects.
- **Files while not connected:** send works, as in item 13's preview (its spec question 12): the items wait in each
  chat as upload bubbles reading "Waiting for connection" and go by themselves, in order, once connected, while
  ZapFast runs. Text waits in the outbox.
- **Not linked:** the sheet shows only **"Link ZapFast to your account first"** and an **Open ZapFast** button,
  which opens the app at onboarding; nothing of the share is kept.

### WhatsApp chat links (F-SYS-3)

- **How links reach ZapFast** (owner, spec question 3): ZapFast declares all three forms. On Android 12 and later, an
  `https` link goes to an app that has verified its website, or else to the browser, and offers no choice; ZapFast
  cannot verify WhatsApp's websites. So `wa.me`, `api.whatsapp.com` and invite links open ZapFast only after the
  owner adds them in Android's "Open by default" settings for ZapFast (and, where the official WhatsApp app is
  installed, turns them off there). The docs get a short how-to. `whatsapp://send` links offer the usual choice.
- **Opening a chat link** opens ZapFast on its chat list (or brings it to the front) and then opens that chat, so
  back from the chat returns to the chat list (PRD §8). A chat that was open is replaced, as opening another chat
  from the list does.
  - When the archive already has a one-to-one chat with that number, it opens at once.
  - Otherwise ZapFast asks WhatsApp whether the number is on WhatsApp first, without saving a contact. **"Opening
    chat…"** shows while it waits. On WhatsApp: the chat opens, empty or with the history the core has, under the
    number WhatsApp answers with (which can differ in form from the link's). Not on WhatsApp: **"This number isn't
    on WhatsApp"**, and the chat list stays.
  - Not connected and no chat in the archive: **"Connect to open this chat"**, and the chat list stays.
  - The owner's own number opens the "You" chat.
  - Links opened quickly one after another: the last one wins; an earlier check that answers late opens nothing.
- **The link's text** (`text=`) is put in the composer's field, not sent (TRD §7.7). If the chat already has a draft,
  the draft is kept and the link's text is dropped (owner, intent question 6). The field's text becomes the chat's
  draft as any typed text does (spec 018).
- **A link that opens no chat** (the core reads no number from it): ZapFast opens on its chat list with **"This link
  doesn't open a chat"**.
- **Not linked:** ZapFast opens at onboarding, as from the launcher; the link is not kept.

### Invite links (F-GRP-5's links; owner, intent question 1)

- **Opening one** opens ZapFast on its chat list with the invite sheet over it (DESIGN InvitePreview). ZapFast first
  looks the group up:
  - **While it looks the group up:** a loading indicator and **"Looking up the group…"**.
  - **Found:** the SoftBurst hero (DESIGN §11) with the group icon in `tertiary`, the group's name, **"Group · 48
    members"**, its description when it has one (up to six lines, then cut with "…"), and **Cancel** (outlined) and
    **Join group** (filled, wider). When admins approve new members, a line under the count reads **"An admin must
    approve new members"** and the button reads **Request to join**.
  - **Already a member** (the group the preview names is in the archive and the owner is in it): the button reads
    **Open chat** and opens it.
  - **The core cannot look it up:** the core's words (for example **"This invite link is invalid or has been
    reset."**, **"This invite link has expired."**) and **Close**.
  - **Not connected:** **"Connect to see this group"** with **Try again**, which looks it up again once tapped.
- **Join group** joins the group (once: the button shows progress and takes no second tap). Joined: the invite sheet
  closes and the group's conversation opens over the chat list. Request sent: it closes with **"Request sent. An
  admin must approve you."** Failed: it stays with the core's words and the button available again.
- **Cancel**, back or swiping down closes the invite sheet; nothing is joined.
- **Not linked:** ZapFast opens at onboarding; the link is not kept.

### Launcher shortcuts (F-SYS-4)

- **Long-pressing ZapFast's icon** shows the top chats, each with its avatar (or initials) and name. Tapping one
  opens that chat with the chat list beneath it.
- **They follow the chat list:** when its first four change (a new message, a pin), the shortcuts change too, within
  about a minute. They are long-lived conversation shortcuts, which Direct Share needs; item 16 decides how it adds
  shortcuts of its own for notifications.
- **A shortcut the owner pinned to the home screen** stays there. One whose chat is archived still opens it. One whose
  chat was left or deleted opens the chat list with **"This chat isn't available"**.
- **Unlinking** (item 6) removes every shortcut, including the copies Android keeps for long-lived ones. Pinned ones
  first lose their chat's name and picture (they read "ZapFast" with its icon) and are then disabled with the
  message ZapFast sets, **"Link ZapFast first"**, which Android shows when one is tapped.

### ZapFast not running

- A share, a link or a shortcut works when ZapFast is not running: it starts the connection service as opening the
  app does (change 006), so the chat list, the archive and the core are there when the sheet or the chat opens.

### The bridge

- The bridge gains the core's commands for reading a chat link, checking a number, opening a chat, and previewing
  and joining an invite, with their events. Nothing changes in the core.

## What will not change

- **The chat list, the conversation and the composer** (items 7 to 13 and the overhaul), except that chats can now be
  opened from outside and a link can put text in the field.
- **Item 13's send preview, quality rules, limits and uploads**, except the one addition above: a share's items go to
  each ticked chat, one upload at a time across the app, and the preview opened from the sheet differs as listed.
- **The core:** no fork change. It already reads chat links (`target::parse`), checks a number without saving a
  contact (`NewContact` with no name), creates a chat (`EnsureChat`) and previews and joins invites, including groups
  where admins approve (`PreviewInvite`, `JoinInvite`); see "Concerns" for where.
- **Permissions:** no new one. Receiving shares and links and publishing shortcuts need none.
- **Notifications** (item 16), **group screens and invite tools** (item 22), **forward** (item 11), **new chat by
  number** (item 21), **app lock and locked chats** (item 23): each is its own build-order item.

## Rules and edge cases

- **Nothing to send** (no text, no readable file, nothing within item 13's limits): the sheet shows **"Nothing to
  send"** and only Close.
- **Text over 65,536 characters** (with the message): send is unavailable and a line reads **"Too long to send"**.
- **A second share while the sheet is open** replaces it; nothing of the first is sent and its copies are deleted.
- **Sharing from ZapFast itself** (item 13's Share) works like any other app; files ZapFast exported that way are
  readable, its other private files are not.
- **Names:** accented, very long, right to left and emoji names are searched and shown as the chat list shows them.
- **Unlinking while the sheet or the invite sheet is open:** it closes and nothing is sent or joined.
- **Rotation, dark and light, right to left, TalkBack, reduced motion, large text (200 %):** the sheet and the invite
  sheet work in each; every control has a spoken label ("Search chats", "Maya Rodriguez, not selected", "Send to 2
  chats", "Join group"); under reduced motion the sheets appear without movement.
- **Logs** never hold shared text, file names, paths, chat names, numbers from links or invite codes (F-SEC-8).

## Alternatives considered

- **Sending a link's text by itself:** a link could send a message in the owner's name without a tap; TRD §7.7 and
  the owner keep it in the field.
- **Joining from the link without a preview:** a tap on a link would add the owner's number to a stranger's group;
  the preview and a Join tap stop that.
- **Opening the app full screen for a share:** the owner would lose their place in the source app; the mock and PRD
  D-25 keep a sheet over it (owner, intent question 5).
- **Following item 13's remembered HD switch for shares:** the owner chose standard quality for the simple sheet,
  with the one-chat send preview for HD (intent question 4).
- **Putting shared text into the field for editing** instead of sending it after the owner's message: one more step
  for every link share (owner, spec question 1).
- **More than 5 chats at once:** looks like bulk sending to WhatsApp (owner, spec question 2).
- **An in-app prompt for "Open by default":** more screens for a one-time setting; a docs how-to is enough (owner,
  spec question 3).
- **Uploading each item once and forwarding it to the other chats:** less data, but every copy after the first would
  carry WhatsApp's "Forwarded" label, and reusing the upload needs a fork change.
- **Opening a chat link with `EnsureChat` alone, without the number check:** a number not on WhatsApp would leave an
  empty chat that can never be sent to.

## Risks and limits

- **Sending to the wrong chat:** every chat is ticked by hand (or by its Direct Share tap), and the button shows the
  count; text cannot be taken back here once sent (message delete is item 11).
- **Data and time grow with the chats:** a share of 30 items to 5 chats is 150 uploads, one at a time; the 5-chat and
  item 13 limits bound it.
- **A failed upload after the sheet closes** shows only in its chat, with retry; nothing outside ZapFast reports it
  until item 16's notifications.
- **Uploads lost when ZapFast is stopped** (item 13): a share's files still uploading when ZapFast is swiped away are
  lost, as item 13 accepts for its own uploads.
- **Any app can hand ZapFast a share or a link:** a share still needs the owner's Send tap, files in ZapFast's own
  storage are refused, and a link only opens a chat or a preview. Opening a chat link with an unknown number asks
  WhatsApp about that number; only one check runs at a time and the last link wins.
- **Joining reveals the owner's number** to the group's members: only the Join group tap joins; hands-on joins only
  in the test group the owner makes (intent, "Revisions").
- **Shortcuts show chat names** on the launcher and in the share sheet. Locked chats (item 23) never appear, and item
  23 removes a chat's shortcuts when it is locked, including the copies Android keeps. App lock (item 23) decides
  whether the sheet, links and shortcuts pass its lock first and whether shortcuts hide names while it is on.
- **Pinned shortcuts after unlink** stay on the home screen as generic, disabled ZapFast shortcuts until the owner
  removes them.

## Acceptance criteria

| ID | When | Then | Checked by |
|---|---|---|---|
| AC-1 | Another app shares text, one image, one PDF, and several mixed files | ZapFast is offered for each | Instrumented test (manifest resolution); hands-on |
| AC-2 | The sheet opens for each kind of share, in light and dark | It matches DESIGN ShareTarget: title, search, the card as "The card" lists, "Recent chats", rows, field, send | Screenshot tests; UI test on the fake core |
| AC-3 | The chat list holds writable, not writable (an admin-only group), archived and pinned chats | The sheet lists the writable ones in the chat list's order; the others are not there | View model test on the fake core |
| AC-4 | Search with case and accent differences; tick while searching; end the search | Rows narrow as typed; ticks are kept | View model test; UI test |
| AC-5 | Tick 1 to 6 chats | Send is available at 1 and shows the count from 2; the sixth is refused with its message | View model test |
| AC-6 | Send text with and without a message to 1 and 2 chats, connected and not | Each chat gets one message: message, blank line, shared text, with its link card; queued in the outbox while not connected; "Sent", "Sent to 2 chats" | Repository test on the fake core; hands-on in "You" and the named contact chat |
| AC-7 | Send 3 photos and a PDF with a message to 1 and 2 chats | Each chat gets the 4 items as upload bubbles, the first with the caption; photos at standard quality without location; one upload at a time; "Sent", "Sent to 2 chats" | Repository test on the fake core; hands-on in "You" and the named contact chat |
| AC-8 | Files share while not connected; then connect | Send works; "Sent"; each chat shows the items as upload bubbles reading "Waiting for connection", which go one at a time once connected | Repository test on the fake core |
| AC-9 | One chat ticked: a tap on the card of a photo share, of a mixed share, of text; edit in the preview and close; send from it | The preview opens only for the photo share, with the items and the message, the Add tile hidden and the chat's draft untouched; closing keeps the edits and asks nothing; sending closes it and the sheet | UI test |
| AC-10 | Files read on arrival: over item 13's count, an unreadable one, one pointing into ZapFast's own storage, a share with nothing usable, text over 65,536 characters | "Reading files…" until done; the messages in "Reading the files" and "Rules and edge cases" show; only what is sendable is kept | View model tests; instrumented test for the storage refusal |
| AC-11 | Close the sheet each way; a second share arrives while it is open; unlink while it is open | Nothing is sent; copies are deleted; the second replaces the first; unlink closes it | UI test |
| AC-12 | Share while not linked; share while ZapFast cannot start its core | "Link ZapFast to your account first" with Open ZapFast, which opens onboarding; "ZapFast couldn't start" with Open ZapFast | UI test |
| AC-13 | Direct Share with a writable top chat and a not-writable one | Only the writable one is offered; tapping it opens the sheet with it ticked and first | Instrumented test; hands-on |
| AC-14 | Each chat-link form, with and without `text=`, upper case, `http`, `www.` | The parsed number and text are as the core's `target::parse` gives them | Unit tests through the bridge on sample links |
| AC-15 | A chat link to a chat in the archive; to a number on WhatsApp not in it; not on WhatsApp; while not connected; to the owner's number; while another conversation is open; two links in a row | Opens at once; checks then opens, saving no contact; "This number isn't on WhatsApp"; "Connect to open this chat"; the "You" chat; replaces the open one; the last wins. Back returns to the chat list each time | View model tests on the fake core; hands-on with "You" and the named contact, after setting "Open by default" |
| AC-16 | A link with text to a chat with no draft, and to a chat with a draft | The field holds the link's text, unsent; the draft is kept and the text dropped | View model test |
| AC-17 | A link that opens no chat; a chat link and an invite link while not linked | "This link doesn't open a chat" on the chat list; onboarding, with the link not kept | Unit test; UI test |
| AC-18 | An invite link: looking up, found, with approval, already a member, invalid, expired, not connected | The invite sheet shows each state with the words and buttons above, in light and dark | Screenshot tests; view model tests on the fake core |
| AC-19 | Join group: joined, request sent, failed; Cancel; unlink while the invite sheet is open | Joined opens the group's conversation; request shows its message; failure keeps the sheet with the core's words; Cancel and unlink join nothing; two taps join once | View model tests; hands-on with the owner's test group |
| AC-20 | The chat list's first four change; a pinned chat is moved up | Long-press on the icon shows the new four within about a minute, in order; Direct Share shows the writable ones among them | Unit test of the shortcut list; hands-on on the launcher |
| AC-21 | Pinned shortcuts to an archived chat and to a left chat; unlink | The archived chat opens; "This chat isn't available" for the left one; after unlink no shortcuts, pinned ones read "ZapFast" with its icon and are disabled | Instrumented test; hands-on |
| AC-22 | A share, a link and a shortcut while ZapFast is not running | Each works, with the connection service started; the sheet shows its loading rows until the chat list is ready | Instrumented test; hands-on |
| AC-23 | TalkBack, reduced motion, right to left, 200 % text, rotation | Spoken labels as listed; no movement under reduced motion; layouts hold | Screenshot tests (RTL, large text); hands-on with TalkBack |
| AC-24 | Logs during a share, a chat link and an invite | No shared text, file name, path, chat name, number or invite code | Unit tests of `toString`s; logcat on the phone |
| AC-25 | The manifest | No new permission is declared | Unit test on the merged manifest |

## Concerns

- **The core's commands, checked in the fork at `android-core` f3e6f0b** (`src/backend/worker.rs`): `NewContact`
  asks WhatsApp with `is_on_whatsapp`, answers with the registered number, and saves a contact only when a name is
  given; `PreviewInvite` returns the group's id, name, description, member count and whether admins approve;
  `JoinInvite` returns joined or waiting for approval. The archive keys one-to-one chats by phone number and turns
  WhatsApp's privacy ids into numbers once it knows the pair; the plan checks that a link to someone known so far
  only by a privacy id never makes a second chat. Decider: the plan.
- **PRD §8** says share targets deep-link straight into a conversation. A share now stays in the source app (owner,
  intent question 5); links and shortcuts still open a conversation. PRD §8 and its changelog say so from this
  spec's acceptance (PRD 1.0.6).
- **DESIGN InvitePreview** draws the group's picture and a row "Tom Becker and 2 others you know are members". The
  core's preview gives neither, so the invite sheet shows the group icon and no such row. Neither mock draws the
  loading, not-linked, not-connected, error, approval or "Reading files…" states; they are drawn in each sheet's
  style. DESIGN.md is locked, so a `DESIGN: …` pull request adds a line for each, and the screenshots differ from
  the mocks there on purpose (DESIGN §13). Decider: the owner, on that pull request.
- **Item 13's spec is accepted** (2026-12-22, PR 51). This spec was checked against it: media now waits in the
  conversation while not connected, so a share's files can be sent offline too ("After send", AC-8). If its plan
  changes the preview or uploads, this spec is checked again. The plan is written once item 13's plan is agreed, and
  builds after item 13 merges (intent, "Constraints"). Decider: the plan.

## Questions for the owner

1. **Shared text and your message.** When you share a link and add a message, send one message with your words, a
   blank line, then the link (with its preview card)? Or put the shared text into the message field for you to edit
   before sending? Recommendation: one message, your words first.
   **Answer (owner, 2026-12-22, "Proceed with recommendations"):** one message, your words first.
2. **How many chats at once.** At most 5 chats in one share, as forward's picker allows (DESIGN Forward)? Or more?
   Recommendation: 5; more looks like bulk sending to WhatsApp.
   **Answer (owner, 2026-12-22, "Proceed with recommendations"):** at most 5.
3. **Links and the official app.** Rely on Android's "Open by default" setting for `wa.me` and invite links, with a
   short how-to in the docs and no in-app prompt? Recommendation: yes.
   **Answer (owner, 2026-12-22, "Proceed with recommendations"):** yes. The EGM review found that the setting is
   needed on every phone on Android 12 and later, not only where the official app is installed; the answer is
   unchanged.
4. **EGM review of this spec.** Run it before you accept the spec, or skip it? Recommendation: run it.
   **Answer (owner, 2026-12-22, "Proceed with recommendations"):** run it; the result is on the header's line.
5. **What the message says after sending.** You chose a short "Sent" after sharing (intent question 5). Files are
   still uploading when the sheet closes, and anything shared while not connected waits until ZapFast connects, so
   "Sent" would say more than is true. Show "Sending to Maya" for files, "Will send when connected" for anything
   shared while not connected, and "Sent" otherwise? Recommendation: yes.
   **Answer (owner, 2026-12-22, "Accept and keep "Sent""):** keep "Sent" after every share, for text and files,
   connected or not. The spec is accepted with it.

## Revisions

- 2026-12-22: the owner's answers to questions 1 to 4 recorded ("Proceed with recommendations"): the text format,
  the 5-chat cap and the "Open by default" how-to are in the body.
- 2026-12-22: checked against item 13's accepted spec: files shared while not connected now wait in the chat as
  item 13's do, and question 5 covers them.
- 2026-12-22: accepted by the owner ("Accept and keep "Sent""): "Sent" after every share (question 5); PRD §8 updated.
- 2026-12-22: EGM review resolved: Direct Share offers only writable top chats; files are read on arrival and
  ZapFast's own private files are refused; one upload at a time across the app; the preview's differences when
  opened from the sheet; link routing on Android 12 and later; core claims checked in the fork; unlink clears
  pinned shortcuts' names; loading and failure states; question 5 added; alternatives, risks and acceptance
  criteria widened.
