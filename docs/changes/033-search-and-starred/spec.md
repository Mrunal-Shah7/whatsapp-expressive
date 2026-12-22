# Spec: search and starred messages

**Status:** Draft
**Triage:** [TR-060](../../triage.md) · **Intent:** [intent.md](intent.md) · **Written:** 2026-12-22
**From:** [PRD §9.2](../../../PRD.md#92-chat-list-chl) F-CHL-4, F-CHL-12; [PRD §9.11](../../../PRD.md#911-organization-search-starred-pinned-labels-archive-org) F-ORG-1, F-ORG-2; PRD §9.15 F-SEC-3, F-SEC-8; DESIGN §6 (Search, Selection toolbar, Candidates for later items), §7 (search bar), §11 "Chats", "ChatsSearch", "ChatSearch", "Starred", `screens/ChatsSearch-*.png`, `screens/ChatSearch-*.png`, `screens/Starred-*.png`
**Modules:** [02 Chat list and organization](../../system-review/02-chat-list-and-organization.md), [03 Conversation and messaging](../../system-review/03-conversation-and-messaging.md), [04 Media, voice and expressions](../../system-review/04-media-voice-and-expressions.md), [10 Platform](../../system-review/10-platform.md)
**EGM review:** not run

<!-- Status becomes: Accepted (owner, YYYY-MM-DD) | Superseded by change NNN.
     EGM review becomes the result line written by the egm-gate skill, or: skipped (role, YYYY-MM-DD): reason.
     It must be one of those two before the status is Accepted.
     Behaviour as a user or caller sees it. How to build it belongs in plan.md. -->

## Summary

The chat list gets a search bar. Expanded, it finds chats, contacts and messages across the archive, with Photos,
Links and Docs chips, and a tap on a message opens its chat at that message. Inside a conversation, Search finds
the chat's messages and steps up and down through them, optionally on one day. A Starred screen lists the starred
messages, of every chat or of one, opens each at its message and can unstar it.

## Words used here

- **From [spec 016](../016-conversation/spec.md#words-used-here) and [spec 019](../019-media-receive/spec.md#words-used-here):**
  the owner, the core, the fork, the archive, the bridge, the fake core, the primary phone, this device.
  **From [spec 015](../015-chat-list/spec.md):** the chat list, a row, the chat list's time words (time of day today,
  "Yesterday", weekday within 7 days, otherwise the short date) and its preview words (for example "Photo",
  "Voice message", a file's name).
- **Build-order items** named here are rows of [the build order](../../README.md#build-order): item 11 message
  actions (starring from the conversation, quote jumps), item 12 media receive, item 13 media send, item 14 voice
  notes, item 15 share and links (the shared name match, opening a chat by number), item 17 chat-list actions (the
  filter row, the Archived screen, the floating selection toolbar), item 21 contacts and contact info, item 22
  groups and group info, item 23 privacy (locked chats), item 28 Settings. **The overhaul** is
  [change 020](../020-expressive-overhaul/spec.md)'s steps; step 3a reworks the conversation's top bar, step 3b the
  chat list's.
- **The search bar:** the bar at the top of Chats, collapsed. **Expanded search:** the full-screen search it opens
  into (DESIGN ChatsSearch). **In-chat search:** search inside one conversation (DESIGN ChatSearch). **The Starred
  screen:** the global list; **a chat's Starred screen:** the same screen for one chat.
- **A hit:** a message that matches. **The query:** what the owner typed, with spaces at either end ignored.
- **A scope:** one of the chips All, Photos, Links, Docs.
- **Matches a name:** the name contains the query when both are compared case- and accent-blind (item 15's shared
  name match: "Jose" finds "José", "ana" finds "Ana").
- **The fork change:** the one change to the core this item needs (owner, intent question 3), described under
  "The core".
- **Intent question N** is a question in [intent.md](intent.md#open-questions); **spec question N** is one at the
  end of this spec.

## What will change

### The search bar on Chats (F-CHL-4)

- Under the "Chats" title, above item 17's filter row, a search bar: 56 dp tall, radius 28, `surfaceContainerHigh`,
  16 dp margins (DESIGN §7), with a search icon and the placeholder **"Search chats and messages"**. Its trailing
  own-avatar chip is left off until item 28 (spec question 1).
- It scrolls away with the list and the title as step 3b's collapsing title does, and comes back when the list is
  pulled down.
- A tap expands it into expanded search with the keyboard up and the field focused.
- The Archived screen's search icon (item 17's screen) opens the same expanded search.

### Expanded search (F-CHL-4, F-CHL-12, F-ORG-1)

- **The header** (DESIGN ChatsSearch): `surfaceContainerHigh` with a bottom radius of 28, holding back, the query
  field, a clear button while the field has text, and the scope chips **All** (selected, with a check), **Photos**,
  **Links**, **Docs**. One scope is selected at a time; choosing one keeps the query.
- **Before typing** (empty query, All): nothing is listed under the header but the hint **"Search chats, contacts
  and messages"**.
- **As the owner types**, results update after a short pause in typing (about 300 ms), in up to three sections,
  each shown only when it has rows:
  1. **"Chats":** every chat whose name matches, in the chat list's order (pinned first, then latest activity), in
     chat-list rows (avatar, name, time, preview). The matching part of the name is bold `primary`.
  2. **"Contacts":** contacts with no chat yet whose name matches (owner, intent question 4), as 68 dp rows with
     avatar and name. Contacts who have a chat appear only under Chats.
  3. **"Messages":** hits from the core, newest first: avatar of the chat, the chat's name and the hit's time in
     the chat list's time words on the first line, and a two-line snippet with the matched text bold `primary`
     (DESIGN ChatsSearch, 76 dp rows). In a group the snippet starts with the sender's name ("Jonas: …"); the
     owner's own messages start "You: ". A hit whose match lies deep in a long message starts the snippet a few
     words before the match, after "…". A photo, video or document hit shows its preview words and its caption or
     file name with the match in bold, and a 40 dp thumbnail at the end where the archive has one.
- **Message hits start at two characters** (spec question 3): a one-character query lists only Chats and Contacts.
- **Scopes:** Photos lists only photo and video hits (spec question 2), Links only messages that contain a web
  link (in the text or a caption), Docs only documents. With a scope selected and the field empty, the scope lists
  that kind across all chats, newest first (WhatsApp does the same). Under a scope, Chats and Contacts are not
  shown. Under Photos the hits are a 3-column grid of thumbnails (as DESIGN MediaDocs draws them), each opening the
  chat at that message.
- **Archived chats** are included and marked (owner, intent question 5): a chat row or a hit from an archived chat
  shows the label **"Archived"** in `onSurfaceVariant` after the name.
- **More than the core returns:** the core returns at most 50 message hits. When it says there were more, the list
  ends with **"Showing the newest 50 messages. Type more to narrow the search."**
- **No results:** **"No results for "{query}""** (with Photos, Links or Docs: "No photos for …", "No links for …",
  "No documents for …"; with an empty field under a scope: "No photos", "No links", "No documents").
- **Taps:** a chat row opens that chat as the chat list does. A contact row opens a new chat with that contact,
  through item 15's open-a-chat command; nothing is sent, and the chat appears in the chat list only once it has a
  message (as item 15's chat links behave). A hit opens the chat at that message ("Opening a chat at a message").
- **Back** from a chat opened here returns to expanded search with the query, the scope and the scroll position as
  they were (spec question 4). Back, or the header's back arrow, from expanded search collapses it to the search bar
  and returns to the chat list as it was, query cleared.
- **Results do not move while open.** A new message that would match is not added until the query or the scope
  changes; a chat that was renamed keeps its row until then. This keeps a row from jumping out from under a tap.

### In-chat search (F-ORG-1)

- **Opening it:** the conversation's top bar gets an overflow menu (none exists today, spec 016) with **Search**
  and **Starred messages**. Search replaces the top bar with a search field (`surfaceContainerHighest`, 48 dp,
  radius 24) with back, clear and a date button (DESIGN ChatSearch). Items 21 and 22 add Search to contact and
  group info later; those open the same thing.
- **As the owner types** (from one character, after the same short pause), the core searches this chat. Every
  match in the bubbles on screen is highlighted `tertiaryContainer`; the current hit's match is drawn `tertiary`
  with a 2 dp ring.
- **The floating toolbar** (owner, intent question 6), at the bottom where the composer was, says **"5 of 5"** and
  has up (older) and down (newer) buttons. It counts oldest first, starts at the newest hit, and scrolls the list so
  the current hit is in view, loading older history from the archive when the hit is older than what is loaded.
  Up is disabled at the oldest hit and down at the newest. The composer is hidden while searching. With no hits the
  toolbar says **"No results"**.
- **More than the core returns:** the core returns at most 80 hits for one chat. When it says there were more, the
  count reads **"80+"** and up stops at the oldest returned, with the toast-like line **"Only the newest 80
  matches"** shown once.
- **The date button** (owner, intent question 7) opens a date picker limited to dates up to today. Picking a day:
  with text in the field, only that day's hits are counted, and a chip with the day ("Nov 12", with ×) shows under
  the field; with an empty field, the list scrolls to that day's first message (or the next day with messages, if
  that day has none, with the line "No messages on Nov 12"). The chip's × removes the day.
- **Closing:** back, or the field's back arrow, closes in-chat search: the top bar and the composer return, the
  highlights go, and the list stays where it is.
- Messages arriving while searching are not counted until the query changes.

### Opening a chat at a message

- Used by message hits, the Starred screens and the date button. The conversation opens with that message
  centred, loading archive pages back to it as needed, and its bubble briefly highlighted (`tertiaryContainer`,
  fading after about 1.5 s; with the phone's remove-animations setting on, it shows without fading and goes
  after 1.5 s).
- If the message is no longer in the archive (deleted, or the chat was cleared), the chat opens at the newest
  message with the line **"This message isn't available anymore"**.
- Back from the chat returns to where the owner came from (expanded search, the Starred screen).
- Item 11 needs the same behaviour for quote taps; whichever item is built first adds it and the other reuses it.

### The Starred screens (F-ORG-2)

- **Reaching them** (owner, intent question 1): the Chats top bar gets an overflow menu (none exists today, spec
  015) with **Starred messages**, opening the Starred screen; the conversation's overflow menu has **Starred
  messages**, opening that chat's Starred screen. Item 28's Settings › Starred and item 21's contact info row come
  later and open the same screens.
- **The screen** (DESIGN Starred): back, the large title **"Starred"** (a chat's: "Starred" with the chat's name
  as the subtitle), a search button, then cards (radius 24, `surfaceContainerLowest`, 1 dp `outlineVariant`), newest
  star first. Each card's header has a 24 dp avatar, **"Sender › Chat"** (an incoming 1:1 message reads "Maya
  Rodriguez › You", an outgoing one "You › Maya Rodriguez", a group message "Jonas › Weekend hiking crew" or "You ›
  Weekend hiking crew"), and the date the message was sent in the chat list's time words. Under it, the message as
  its bubble in the conversation, read-only, with a star in its meta row. A photo, video or document shows as its
  bubble does (thumbnail, file card); a voice note as its bubble, not playable here.
- **A tap** on a card opens the chat at that message.
- **Search** filters the cards to those whose text, caption, file name, sender or chat name matches (the shared
  name match); "No starred messages match "{query}"" when none.
- **Live:** a star added or removed on the primary phone or another device adds or removes the card while the
  screen is open.
- **Unstar** (owner, intent question 2): a long press on a card opens a menu with **Unstar**. The card leaves the
  list and a snackbar says **"Unstarred"** with **Undo**, which stars it again. While not connected, Unstar is shown
  disabled with "You're offline", because WhatsApp must accept the change. If WhatsApp refuses, the card comes back
  with the snackbar "Couldn't unstar. Try again." The unstar syncs to the primary phone.
- **Empty:** **"No starred messages"** with **"Star a message on your phone and it shows up here."** (a chat's:
  "No starred messages in this chat"). Item 11 changes the second line when starring in ZapFast exists.

### Locked chats

- Locked chats (item 23) never appear in search, contacts or the Starred screens. The core already leaves them out
  of the starred list; the fork change leaves them out of message hits; chat rows come from the chat list, which
  already hides them.

### The core (one fork pull request, owner, intent question 3)

- The global message search takes a scope (all, photos and videos, links, documents), leaves out locked chats,
  and says when there were more hits than it returned. With a scope and an empty query, it returns that kind across
  all chats, newest first.
- Nothing else in the core changes. Its other commands this item uses (search one chat with a day range, the
  starred list, star and unstar, loading history from a message) exist today and cross the bridge with this item.

## What will not change

- **The chat list's rows, order, filters, Archived row and actions** (spec 015; item 17): search adds the bar above
  them and leaves them as they are.
- **The conversation** (spec 016, items 10 to 14, step 3a): apart from the overflow menu, in-chat search and the
  opening highlight, it reads, scrolls and sends as before.
- **Starring from the conversation** stays item 11's. This item only lists, opens and unstars.
- **What is searched:** the core's archive on this device. Nothing is searched on WhatsApp's servers, and nothing
  the primary phone has not synced to this device is found.
- **No new permission, setting or notification.**
- **The search bar's own-avatar chip** and other Chats top-bar buttons (the camera is item 13's) are not added here.

## Rules and edge cases

- **Case and accents in messages:** the core matches message text case-blind for the English alphabet only, and
  does not fold accents: "cafe" does not find "café" in a message, though it does in a chat name. Written here so
  the owner is not surprised; see "Risks and limits".
- **Special characters:** `%`, `_` and `\` in the query are searched as themselves.
- **Very long queries** are searched as typed; the field takes up to 200 characters.
- **Right-to-left and emoji names and text** are searched and drawn as the chat list and the conversation draw them.
- **Formatting marks** (`*bold*`, `_italic_`) in a snippet are drawn as the conversation draws them; the match is
  still bold `primary`.
- **Deleted messages** ("This message was deleted") and edited messages: hits show the current text; a deleted
  message is not a hit.
- **A chat with no name** (an unknown number) matches by its number as the chat list shows it.
- **Offline or not yet linked:** search and the Starred screens read the archive, so they work offline; only
  Unstar needs the connection. Before linking finishes, the Chats screen is not shown, so neither is search.
- **Rotation, the keyboard and process death:** the query, the scope, the selected day and the current hit
  survive rotation and the keyboard opening; after the process is killed, the app reopens on the chat list
  without search.
- **Large text (200 %) and TalkBack:** every row, chip and toolbar button has a spoken label ("Search chats and
  messages", "Photos, not selected", "Hit 4 of 5", "Previous match", "Next match", "Starred message from Maya
  Rodriguez in You, Today, Parking code…"). Highlights are not the only cue: TalkBack reads "match" around the
  current hit's words.
- **Speed:** results appear within 300 ms of the pause on the owner's archive (PRD G-4's feel); the list does not
  drop frames while typing.
- **Logs:** queries, hits and starred text are never logged (PRD F-SEC-8).

## Alternatives considered

- **Narrow the newest 50 hits on the app side for the scopes, with no core change:** rejected by the owner (intent
  question 3); an older photo would be missed.
- **Search messages from the first character:** one character matches almost every message and floods the list;
  two is where results become useful.
- **A docked toolbar for in-chat search:** rejected by the owner (intent question 6); the floating one matches the
  mock and the selection toolbars.
- **Read-only Starred screens until item 11:** rejected by the owner (intent question 2); unstarring here costs one
  bridge command item 11 needs anyway.
- **Live-updating results:** rows that move while the owner reaches for one are worse than results a few seconds
  old; a new query refreshes them.

## Risks and limits

- **Accented and non-English text in messages** is matched less well than names (see "Rules"). Folding accents in
  the core's search is a larger fork change; left for later and written here so it is a known limit, not a bug.
- **Only the archive is searched.** Messages older than what the primary phone synced are not found; the in-chat
  date picker can still reach them once older history is loaded (spec 016).
- **Unstar reaches the real account** and syncs to the primary phone. It is undoable for the length of the
  snackbar, and hands-on checks use only the owner's "You" chat and the contact chat named for items 13 to 15
  (owner, intent question 8).
- **Highlighted text on screen** shows what the owner searched for; anyone looking at the screen sees it, as with
  any open chat. Locked chats stay out, so search never shows a locked chat's text.
- **Two items add the same pieces** (opening at a message with item 11; the floating toolbar with items 11 and 17;
  the shared name match with item 15). Whichever is built first adds the piece; the plan names it so the second
  reuses it instead of writing another.

## Acceptance criteria

| ID | When | Then | Checked by |
|---|---|---|---|
| AC-1 | Chats opens, in light and dark | The search bar shows under the title as DESIGN §7 sizes it, with the placeholder, and no avatar chip | Screenshot tests |
| AC-2 | The owner taps the search bar, then back | Expanded search opens with the keyboard and the four chips, All selected; back returns to the chat list as it was | UI test on the fake core |
| AC-3 | Typing a query that matches chat names, contacts without chats and messages (sample data) | Chats, Contacts and Messages sections in that order, matches bold `primary`, hits newest first with snippets as described; in light and dark it matches DESIGN ChatsSearch | View model test; screenshot tests |
| AC-4 | A one-character query | Only Chats and Contacts are listed | View model test |
| AC-5 | Case and accent differences in chat names | "jose" finds "José" | Unit test (shared name match) |
| AC-6 | Each scope, with a query and with an empty field | Only that kind is listed, from all chats, newest first; Chats and Contacts hidden; Photos as a grid | View model test on the fake core; fork tests |
| AC-7 | A query with more hits than the core returns | The "Showing the newest 50 messages…" line ends the list | View model test |
| AC-8 | No results, under All and under each scope | The exact "No results…", "No photos…" words | View model test |
| AC-9 | A hit from an archived chat; a locked chat with a matching message | The archived one is labelled "Archived"; the locked one is absent everywhere | View model test; fork tests |
| AC-10 | Tap a message hit, then back | The chat opens at that message, highlighted, older pages loaded as needed; back returns to the same query, scope and scroll | UI test on the fake core |
| AC-11 | Tap a hit whose message was deleted since | The chat opens at the newest message with "This message isn't available anymore" | View model test |
| AC-12 | Tap a contact row | A new chat with the contact opens; nothing is sent | UI test on the fake core |
| AC-13 | In a conversation, overflow › Search, type a query with 5 hits | Highlights in the bubbles, the current one ringed; toolbar "5 of 5"; up and down move and scroll, loading older pages; disabled at the ends; in light and dark it matches DESIGN ChatSearch | View model test; UI test; screenshot tests |
| AC-14 | In-chat search with more than 80 hits | "80+" and the one-time line | View model test |
| AC-15 | The date button with text, and with an empty field, on a day with and without messages | Day-limited count with the day chip; or a scroll to that day's first message, or the next day with the line | View model test; UI test |
| AC-16 | Closing in-chat search | Top bar and composer back, highlights gone, list where it was | UI test |
| AC-17 | Chats overflow › Starred messages; conversation overflow › Starred messages | The global and the chat's Starred screens, cards as described, newest star first; in light and dark they match DESIGN Starred | View model test; screenshot tests |
| AC-18 | A star added or removed on the primary phone while the Starred screen is open | The card appears or leaves without a refresh | View model test on the fake core; hands-on |
| AC-19 | Unstar a card, then Undo; Unstar offline; WhatsApp refuses | Card leaves with "Unstarred" and Undo restores it; disabled with "You're offline"; card returns with "Couldn't unstar. Try again." | View model test on the fake core; hands-on in "You" and the named contact chat |
| AC-20 | No starred messages, globally and in one chat | The empty words as written | Screenshot tests |
| AC-21 | Rotation and the keyboard during expanded and in-chat search | Query, scope, day and current hit are kept | UI test |
| AC-22 | TalkBack and 200 % text on the three screens | Every control is labelled as listed; nothing is clipped | Hands-on checklist row |
| AC-23 | Any search or starred screen in use | No query, hit or starred text in logcat | Hands-on checklist row (log check) |
| AC-24 | The owner's real archive | Results within about 300 ms of the pause; scrolling the results stays smooth | Hands-on |

## Concerns

None. The fork change follows CLAUDE.md "Bundle core changes": one fork pull request, from the owner's computer.

## Questions for the owner

1. **The search bar's own-avatar chip.** The Chats mock shows the owner's avatar at the end of the search bar; in
   WhatsApp-like apps it opens Settings, which is item 28. Leave it off until item 28, as spec 015 left it?
   Recommendation: leave it off; item 28 adds it with somewhere to go.
   **Answer (owner, 2026-12-22, "accept"):** leave it off until item 28.
2. **What Photos covers.** Photos only, or photos and videos (and GIFs), as the media viewer and DESIGN MediaDocs
   group them? Recommendation: photos, videos and GIFs.
   **Answer (owner, 2026-12-22, "accept"):** photos, videos and GIFs.
3. **When message hits start.** From two characters (one matches almost everything), or from the first?
   Recommendation: two.
   **Answer (owner, 2026-12-22, "accept"):** from two characters.
4. **Back from a chat opened from search.** Return to expanded search with the query and scroll kept (as WhatsApp
   does), or to the chat list? Recommendation: back to the search.
   **Answer (owner, 2026-12-22, "accept"):** back to the search, as it was left.
5. **EGM review of this spec** (CLAUDE.md, the cycle, step 4): install the EGM add-on for this thread session and
   run it here, run it in your own session, or skip it? Recommendation: install it here for this session; it needs
   your yes to install.
   **Answer (owner, 2026-12-22, "accept"):** install it for this thread session and run it here.

## Revisions

None.
