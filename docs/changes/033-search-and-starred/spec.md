# Spec: search and starred messages

**Status:** Accepted (owner, 2026-12-22)
**Triage:** [TR-060](../../triage.md) · **Intent:** [intent.md](intent.md) · **Written:** 2026-12-22
**From:** [build order](../../README.md#build-order) item 18; [PRD §9.2](../../../PRD.md#92-chat-list-chl) F-CHL-4, F-CHL-12; [PRD §9.11](../../../PRD.md#911-organization-search-starred-pinned-labels-archive-org) F-ORG-1, F-ORG-2; [PRD §9.15](../../../PRD.md#915-privacy-and-security-sec) F-SEC-3, F-SEC-8; [DESIGN.md](../../design/DESIGN.md) §6 (Search, Selection toolbar, Candidates for later items), §7 (search bar), §11 "Chats", "ChatsSearch", "ChatSearch", "Starred", "MediaDocs", `screens/ChatsSearch-*.png`, `screens/ChatSearch-*.png`, `screens/Starred-*.png`
**Modules:** [02 Chat list and organization](../../system-review/02-chat-list-and-organization.md), [03 Conversation and messaging](../../system-review/03-conversation-and-messaging.md), [04 Media, voice and expressions](../../system-review/04-media-voice-and-expressions.md), [10 Platform](../../system-review/10-platform.md)
**EGM review:** spec 2026-12-22: 1 blocker, 19 major, 30 nit; 40 fixed, 0 contested, 3 escalated, 7 declined

<!-- Status becomes: Accepted (owner, YYYY-MM-DD) | Superseded by change NNN.
     EGM review becomes the result line written by the egm-gate skill, or: skipped (role, YYYY-MM-DD): reason.
     It must be one of those two before the status is Accepted.
     Behaviour as a user or caller sees it. How to build it belongs in plan.md. -->

## Summary

The chat list gets a search bar that expands to find chats, contacts and messages, with Photos, Links and Docs
chips; a message hit opens its chat at that message. Inside a conversation, Search steps through the chat's hits,
optionally on one day, and Starred screens list the starred messages of every chat or of one, open each at its
message and can unstar it.

## Words used here

- **From [spec 016](../016-conversation/spec.md#words-used-here) and [spec 019](../019-media-receive/spec.md#words-used-here),
  in short:** **the owner** is the one person who uses ZapFast; **the core** is the Rust WhatsApp engine ZapFast runs
  on, and **the fork** is the owner's copy of it; **the archive** is the core's database of messages on this device;
  **the bridge** is the layer the app talks to the core through; **the fake core** stands in for the core in tests;
  **the primary phone** is the owner's phone with WhatsApp, which this device is linked to.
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
- **The message rule:** how the core matches message text (see "Rules and edge cases").
- **The "You" chat:** the owner's chat with their own number.
- **The fork change:** the one change to the core this item needs (owner, intent question 3), listed under
  "The core". CLAUDE.md's "Bundle core changes" rule asks for every core change to be decided up front and made in
  one fork pull request, because each one rebuilds the core in CI.
- **EGM:** the fresh-reader review of this spec run before the owner accepts it (SDLC-GUIDE §6.7).
- **Intent question N** is a question in [intent.md](intent.md#open-questions); **spec question N** is one at the
  end of this spec.

## What will change

### The search bar on Chats (F-CHL-4)

- Under the "Chats" title, above item 17's filter row, the search bar as DESIGN §7 draws it, with a search icon
  and the placeholder **"Search chats and messages"**. Its trailing own-avatar chip is left off until item 28 (spec
  question 1).
- It scrolls away with the list and the title as step 3b's collapsing title does, and comes back as soon as the
  list is scrolled back down by any amount, while the large title only returns at the top (owner, 2026-12-25, plan
  part 2 question 2).
- A tap expands it into expanded search with the keyboard up and the field focused.
- The Archived screen's search icon (item 17's screen) opens the same expanded search.

### Expanded search (F-CHL-4, F-CHL-12, F-ORG-1)

- **The header** (DESIGN ChatsSearch): back, the query field, a clear button while the field has text, and the
  scope chips **All** (selected, with a check), **Photos**, **Links**, **Docs**. One scope is selected at a time;
  choosing one keeps the query.
- **Before typing** (empty query, All): nothing is listed under the header but the hint **"Search chats, contacts
  and messages"**.
- **As the owner types**, results update after a pause in typing of about 300 ms, in up to three sections, each
  shown only when it has rows. While the core is still searching, a thin progress bar shows under the header.
  1. **"Chats":** every chat whose name matches, pinned first, then latest activity, in chat-list rows (DESIGN
     ChatsSearch). The matching part of the name is bold `primary`. The chats come from all of the bridge's chats
     except locked chats, channels and Status, so archived chats are included.
  2. **"Contacts":** contacts whose name matches and who have no chat of any kind, locked and archived chats
     included (owner, intent question 4), as DESIGN ChatsSearch draws contact rows. A contact whose only chat is
     locked is not listed.
  3. **"Messages":** hits from the core, newest first, as DESIGN ChatsSearch draws them: the chat's avatar, the
     chat's name and the hit's time in the chat list's time words, and a two-line snippet with the matched text bold
     `primary`. In a group the snippet starts with the sender's name ("Jonas: …"); the owner's own messages start
     "You: ". When the match starts after the snippet's first line, the snippet starts three words before the match,
     after "…". A photo, video or document hit shows its preview words and its caption or file name with the match
     in bold, and a thumbnail at the end where the archive has one. A poll hit shows "Poll: " and its question; a
     contact card hit shows "Contact: " and the name; a location hit shows "Location: " and the place name; the
     match is bold in each.
- **Message hits start at two characters** (spec question 3): a one-character query lists only Chats and Contacts.
  With Photos, Links or Docs selected, a one-character query shows what an empty field shows, that kind across all
  chats, until the second character (owner, 2026-12-22, plan review).
- **Scopes:** Photos lists only photos, videos and GIFs (spec question 2); Links only text messages with a web link,
  by the same rule the chat's own Links tab uses (DESIGN MediaDocs); Docs only documents. With a scope selected and
  the field empty, the scope lists that kind across all chats, newest first. Under a scope, Chats and Contacts are
  not shown. Under Photos the hits are a 3-column grid of thumbnails as DESIGN MediaDocs draws them, each opening
  the chat at that message.
- **Archived chats** are included and marked (owner, intent question 5): a chat row or a hit from an archived chat
  shows the label **"Archived"** in `onSurfaceVariant` after the name.
- **More than the core returns:** the core returns at most 50 message hits. When it says there were more, the list
  ends with **"More results: refine your search"** (intent question 3). With an empty field under a scope, it ends
  instead with **"Showing the newest 50 photos"** ("… links", "… documents").
- **No results:** **"No results for “{query}”"** (with Photos, Links or Docs: **"No photos for “{query}”"**,
  **"No links for “{query}”"**, **"No documents for “{query}”"**; with an empty field under a scope: **"No
  photos"**, **"No links"**, **"No documents"**).
- **If the search fails** (the core reports an error): **"Couldn't search. Try again."** in place of the results,
  with a **Try again** button.
- **Taps:** a chat row opens that chat as the chat list does. A contact row opens a new chat with that contact,
  through item 15's open-a-chat command; nothing is sent, and the chat appears in the chat list only once it has a
  message (as item 15's chat links behave). A hit opens the chat at that message ("Opening a chat at a message").
- **Back** from a chat opened here returns to expanded search with the query, the scope and the scroll position as
  they were (spec question 4). Back, or the header's back arrow, from expanded search collapses it to the search bar
  and returns to the chat list as it was, query cleared.
- **Results do not move while open.** They stay as they were until the query or the scope changes: a new message
  that would match is not added, and a renamed chat keeps its row. This keeps a row from jumping out from under a
  tap.

### In-chat search (F-ORG-1)

- **Opening it:** the conversation's top bar gets an overflow menu (none exists today, spec 016) with **Search**
  and **Starred messages**. Search replaces the top bar with the search field DESIGN ChatSearch draws, with back,
  clear and a date button. Items 21 and 22 add Search to contact and group info later; those open the same thing.
- **As the owner types** (from one character, after the same pause; one chat is small enough that one character
  is useful), the core searches this chat. Every match in the bubbles on screen is highlighted `tertiaryContainer`;
  the current hit's match is drawn `tertiary` with a 2 dp ring. Highlights follow the message rule, not the name
  match. A hit whose match is in something the bubble does not show as text (a contact card's name, a place) rings
  the whole bubble.
- **The floating toolbar** (owner, intent question 6), at the bottom where the composer was, says **"5 of 5"** and
  has up (older) and down (newer) buttons. It counts oldest first, starts at the newest hit, and scrolls the list so
  the current hit is in view, loading older history from the archive when the hit is older than what is loaded.
  Up is disabled at the oldest hit and down at the newest. The composer is hidden while searching. With no hits the
  toolbar says **"No results"**. If the search fails, it says **"Couldn't search"**.
- **More than the core returns:** the core returns at most 80 hits for one chat and already says when there were
  more. Then the toolbar reads **"80 of 80+"** at the newest hit, counting down as up is pressed, and up stops at the
  oldest returned hit. A snackbar **"Only the newest 80 matches"** shows the first time up reaches it in that search.
- **The date button** (owner, intent question 7) opens a date picker limited to dates up to today. A day runs from
  midnight to midnight on the phone's clock and time zone. Picking a day limits the hits to that day, and a chip
  with the day ("Nov 12", with ×) shows under the field. With text in the field, the hits are that day's matches.
  With an empty field, the hits are all of that day's messages, stepped through with the toolbar (EGM 3 below).
  With none, the toolbar says **"No messages on Nov 12"**. The chip's × removes the day.
- **Closing:** back, or the field's back arrow, closes in-chat search: the top bar and the composer return, the
  highlights go, and the list stays where it is.
- Messages arriving while searching are not counted until the query changes.

### Opening a chat at a message

- Used by message hits, the Starred screens and in-chat search. The conversation opens with that message centred,
  loading archive pages back to it as needed, and its bubble briefly highlighted (`tertiaryContainer`, fading after
  about 1.5 s; with the phone's remove-animations setting on, it shows without fading and goes after 1.5 s).
- The core loads at most 2000 messages from the target toward what is already loaded, in one step, with a
  **"Loading…"** row at the top of the list meanwhile. When the target is more than 2000 messages back, the newest
  messages are let go from the loaded window, as when scrolling far back, so no gap is left; the way back to the
  newest messages shows (owner, 2026-12-22, plan review).
- If the message is no longer in the archive (deleted, or the chat was cleared), the chat opens at the newest
  message with the snackbar **"This message isn't available anymore"**.
- If the message cannot be read from the archive, the chat opens at the newest message with the snackbar
  **"Couldn't open this message. Try again."** (owner, 2026-12-22, plan question 2).
- Back from the chat returns to where the owner came from (expanded search, the global Starred screen). From a
  chat's own Starred screen, which is opened over that chat, a tap closes the Starred screen and the chat under it
  moves to the message, so Back from the chat goes where the chat was opened from (owner, 2026-12-25, plan part 2
  question 3).
- Item 11 needs the same behaviour for quote taps (see "Risks and limits", shared pieces).

### The Starred screens (F-ORG-2)

- **Reaching them** (owner, intent question 1): the Chats top bar gets an overflow menu (none exists today, spec
  015) with **Starred messages**, opening the Starred screen; the conversation's overflow menu has **Starred
  messages**, opening that chat's Starred screen. Item 28's Settings › Starred and item 21's contact info row come
  later and open the same screens.
- **The screen** (DESIGN Starred): back, the large title **"Starred"** (a chat's: "Starred" with the chat's name
  as the subtitle), a search button, then cards as DESIGN Starred draws them, newest star first. Each card's header
  has the avatar, **"Sender › Chat"** (an incoming 1:1 message reads "Maya Rodriguez › You", an outgoing one "You ›
  Maya Rodriguez", a group message "Jonas › Weekend hiking crew" or "You › Weekend hiking crew"), and the date the
  message was sent in the chat list's time words. Under it, the message as its bubble in the conversation,
  read-only, with a star in its meta row. A photo, video or document shows as its bubble does (thumbnail, file
  card); a voice note as its bubble, not playable here.
- **The newest 200 stars:** the core lists at most the 200 most recent stars, across all chats, with no sign of
  more. A chat's Starred screen shows that chat's share of those 200.
- **A tap** on a card opens the chat at that message.
- **Search** filters the cards to those whose text, caption, file name, sender or chat name matches by the shared
  name match, which is accent-blind (unlike the message rule; the cards are already loaded, so the app matches them
  itself). **"No starred messages match “{query}”"** when none.
- **Live:** a star added or removed on the primary phone or another device adds or removes the card while the
  screen is open.
- **Unstar** (owner, intent question 2; EGM 1 below): a long press on a card opens a menu with **Unstar**. The card
  leaves the list at once and a snackbar says **"Unstarred"** with **Undo**. The unstar is sent to WhatsApp only
  when the snackbar closes without Undo, or at once when the owner leaves the screen; Undo puts the card back and
  sends nothing. While not connected, Unstar is shown disabled with "You're offline", because WhatsApp must accept
  the change. If WhatsApp refuses, or no answer comes within 10 s, the list reloads from the archive, which only
  changes once WhatsApp accepts, and a snackbar says **"Couldn't unstar. Try again."** If the app is killed while the
  snackbar shows, the unstar is not sent and the message stays starred. The unstar syncs to the primary phone.
- **If loading fails:** **"Couldn't load starred messages. Try again."** with a **Try again** button.
- **Empty:** **"No starred messages"** with **"Star a message on your phone and it shows up here."** (a chat's:
  "No starred messages in this chat"). Item 11 changes the second line when starring in ZapFast exists.

### Locked chats

- Locked chats (item 23) never appear in search, in the Contacts section or on the Starred screens. The core
  already leaves them out of the starred list; the fork change leaves them out of message hits; the chat rows leave
  them out; and a contact whose only chat is locked is not listed under Contacts.

### The core (one fork pull request, owner, intent question 3)

The fork change, in full:

1. The global message search takes a scope: all, photos and videos (GIFs included), links, documents. Links uses
   the rule the core's per-chat Links list already uses; photos, videos and documents use its existing kind filters.
2. With a scope and an empty query, it returns that kind across all chats, newest first.
3. It leaves out messages from locked chats, channels and Status.
4. It says when there were more hits than it returned, by fetching one extra hit, as one chat's search already does.
5. Its answer repeats the scope as well as the query, so a late answer for another scope is ignored.
6. The query keeps its case (EGM 2 below), so a message typed exactly as stored is always found.

Nothing else in the core changes. The other commands and events this item uses exist today and cross the bridge
with this item: search one chat with a day range and its hits (which already say when there were more), the
starred list, star and unstar and the star-changed event, loading history from a message, and the
history-unavailable event that ends a load that cannot be read.

## What will not change

- **The chat list's rows, order, filters, Archived row and actions** (spec 015; item 17): search adds the bar above
  them and leaves them as they are.
- **The conversation** (spec 016, items 10 to 14, step 3a): apart from the overflow menu, in-chat search and the
  opening highlight, it reads, scrolls and sends as before.
- **Starring from the conversation** stays item 11's. This item only lists, opens and unstars.
- **What is searched:** the core's archive on this device. Nothing is searched on WhatsApp's servers, and nothing
  the primary phone has not synced to this device is found, the date button included.
- **No new permission, setting or notification.**
- **The search bar's own-avatar chip** and other Chats top-bar buttons (the camera is item 13's) are not added here.

## Rules and edge cases

- **Case and accents in messages (the message rule):** the core matches message text containing the query,
  case-blind for the English alphabet only, with no accent folding: "cafe" does not find "café" in a message, though
  it does in a chat name. Any other letter is found when typed as the message has it, or typed in either case when the
  message has it small: "Éclair" and "ÉCLAIR" find a message "Éclair", any case of "éclair" finds "éclair", and only
  "éclair" misses "Éclair". A query typed exactly as the message has it is always found (fork change 6).
- **Special characters:** `%`, `_` and `\` in the query are searched as themselves (the core already escapes them).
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
  Rodriguez, Today, Parking code…"). Highlights are not the only cue: TalkBack reads "match" around the current hit's
  words.
- **Speed:** while the core searches, the progress bar shows and typing and scrolling stay smooth. How long a
  search takes on the owner's archive is measured in the hands-on check and written in build.md, with 300 ms the
  aim (PRD G-4).
- **Logs:** queries, hits and starred text are never logged (PRD F-SEC-8).

## Alternatives considered

- **Narrow the newest 50 hits on the app side for the scopes, with no core change:** rejected by the owner ([intent
  question 3](intent.md#open-questions)); an older photo would be missed.
- **Leave contacts without a chat to item 21:** rejected by the owner ([intent question 4](intent.md#open-questions)).
- **Leave archived chats out of search:** rejected by the owner ([intent question 5](intent.md#open-questions)).
- **Leave the date button for later:** rejected by the owner ([intent question 7](intent.md#open-questions)).
- **Search messages from the first character:** one character matches almost every message in the archive;
  the owner chose two ([spec question 3](#questions-for-the-owner)). In one chat, one character is kept.
- **A docked toolbar for in-chat search:** rejected by the owner ([intent question 6](intent.md#open-questions));
  the floating one matches the mock and the selection toolbars.
- **Read-only Starred screens until item 11:** rejected by the owner ([intent question 2](intent.md#open-questions));
  unstarring here costs one bridge command item 11 needs anyway.
- **Live-updating results:** rejected by author: rows would move while the owner reaches for one; results stay as
  they were until the query or scope changes.
- **Paging past the 50 and 80 hits, a full-text index, accent folding, a chat filter for the starred list, and a
  per-message unstar failure event in the core:** rejected by author (EGM review): each grows the fork change for a
  one-person archive; the limits are stated under "Risks and limits" instead.
- **A jump to the next day with messages for an empty date:** rejected by the owner (EGM 3 below); the core cannot
  find a day's first message.
- **Whether the bar uses `AppBarWithSearch`** (DESIGN §6) is left to the plan: it decides how, not what.

## Risks and limits

- **Matching in messages** follows the message rule ("Rules and edge cases"). Accent folding needs a larger fork
  change; it is left for later.
- **Search can be slow on a large archive:** the core reads every message for a global search, and while it does,
  sends, history pages and unstars wait behind it. The core already drops a search that a newer query replaces.
  The time is measured (see Speed); a search index is a later fork change if it is needed.
- **Caps:** the newest 50 global hits, the newest 80 in one chat, and the newest 200 stars. Older ones are not
  reachable from these screens; the owner narrows with more words or a day.
- **Opening an old message** loads up to 2000 messages in one step; it takes longer than a page of scrolling for a
  target years back in a busy chat.
- **Unstar reaches the real account** and syncs to the primary phone, a few seconds after the snackbar closes.
  Hands-on checks use only the owner's "You" chat and the contact chat named for items 13 to 15 (owner, intent
  question 8).
- **The fork change** rebuilds the core in CI, and this item waits on that one fork pull request.
- **Shared pieces:** opening at a message (with item 11's quote jumps); the floating toolbar (with items 11 and
  17); the shared name match (item 15); the Photos grid (DESIGN MediaDocs, a later item's screen); and the Chats and
  conversation overflow menus (later items add rows). Whichever item is built first adds the piece; the plan names
  it so the second reuses it instead of writing another.

## Acceptance criteria

| ID | When | Then | Checked by |
|---|---|---|---|
| AC-1 | Chats opens, in light and dark | The search bar shows under the title as DESIGN §7 draws it, with the placeholder, and no avatar chip | Screenshot tests |
| AC-2 | The owner taps the search bar, then back; and taps the Archived screen's search icon | Expanded search opens with the keyboard and the four chips, All selected; back returns to the chat list as it was; the icon opens the same search | UI test on the fake core |
| AC-3 | Typing a query that matches chat names, contacts without chats and messages (sample data) | Chats, Contacts and Messages sections in that order, matches bold `primary`, hits newest first; snippets with "Jonas: " and "You: " prefixes, the "…" start after the first line, and poll, contact and location words; in light and dark it matches DESIGN ChatsSearch | View model test; screenshot tests |
| AC-4 | A one-character query, under All and under a scope | Only Chats and Contacts are listed; under a scope, that kind across all chats | View model test |
| AC-5 | Case and accent differences in chat names; "Éclair", "ÉCLAIR" and "éclair" against a message "Éclair", and "ÉCLAIR" against a message "éclair" | "jose" finds "José"; "Éclair" and "ÉCLAIR" find "Éclair", "éclair" misses it, and "ÉCLAIR" finds "éclair" | Unit test (shared name match); fork tests |
| AC-6 | Each scope, with a query and with an empty field | Only that kind is listed (Photos with videos and GIFs), from all chats, newest first; Chats and Contacts hidden; Photos as a grid | View model test on the fake core; fork tests |
| AC-7 | More hits than the core returns, with a query and with an empty field under a scope | "More results: refine your search", or "Showing the newest 50 photos" | View model test |
| AC-8 | No results, under All and under each scope; the core reports an error | The exact "No results…", "No photos…" words; "Couldn't search. Try again." | View model test |
| AC-9 | A hit from an archived chat; a locked chat with a matching message; the contact of a locked chat; a channel or Status message that matches | The archived one is labelled "Archived"; the locked chat, its contact and the channel and Status messages are absent everywhere | View model test; fork tests |
| AC-10 | Tap a message hit, then back | The chat opens at that message, highlighted, older pages loaded as needed; back returns to the same query, scope and scroll | UI test on the fake core |
| AC-11 | Tap a hit whose message was deleted since; a target more than 2000 messages back | The chat opens at the newest message with "This message isn't available anymore"; the old target opens with no gap, after the "Loading…" row, in one step | View model test on the fake core |
| AC-12 | Tap a contact row | A new chat with the contact opens; nothing is sent | UI test on the fake core |
| AC-13 | In a conversation, overflow › Search, type a query with 5 hits | Highlights in the bubbles, the current one ringed; toolbar "5 of 5"; up and down move and scroll, loading older pages; disabled at the ends; in light and dark it matches DESIGN ChatSearch | View model test; UI test; screenshot tests |
| AC-14 | In-chat search with more than 80 hits | "80 of 80+", counting down; up stops at the oldest returned; the snackbar once | View model test |
| AC-15 | The date button with text, and with an empty field, on a day with and without messages | Only that day's hits, with the day chip; with an empty field, that day's messages as hits; "No messages on {day}" | View model test; UI test |
| AC-16 | Closing in-chat search; a message arrives while searching | Top bar and composer back, highlights gone, list where it was; the new message is not counted | UI test; view model test |
| AC-17 | Chats overflow › Starred messages; conversation overflow › Starred messages; a tap on a card; search on the screen | The global and the chat's Starred screens, cards as described, newest star first; the tap opens the chat at the message; search filters, with the no-match words; in light and dark they match DESIGN Starred | View model test; UI test; screenshot tests |
| AC-18 | A star added or removed on the primary phone while the Starred screen is open | The card appears or leaves without a refresh | View model test on the fake core; hands-on |
| AC-19 | Unstar then Undo; Unstar and wait; Unstar then leave; Unstar offline; WhatsApp refuses or does not answer | Undo puts the card back and sends nothing; the unstar is sent when the snackbar closes, or on leaving; disabled with "You're offline"; the list reloads with "Couldn't unstar. Try again." | View model test on the fake core; hands-on in "You" and the named contact chat |
| AC-20 | No starred messages, globally and in one chat; loading fails | The empty words as written; "Couldn't load starred messages. Try again." | Screenshot tests; view model test |
| AC-21 | Rotation and the keyboard during expanded and in-chat search; a scroll of the result list | Query, scope, day and current hit are kept; results do not change until the query changes | UI test; view model test |
| AC-22 | TalkBack and 200 % text on the three screens | Every control is labelled as listed; nothing is clipped | Hands-on checklist row |
| AC-23 | Any search or starred screen in use | No query, hit or starred text in logcat | Hands-on checklist row (log check) |
| AC-24 | The owner's real archive | The time from the pause to results is measured and written in build.md; typing and scrolling stay smooth while the core searches | Hands-on checklist row (speed) |

## Concerns

- **The overflow menus land on top bars the overhaul is reworking** (steps 3a and 3b). The plan for the screens is
  written once those steps merge, as for items 13 to 15.
- **This item depends on item 17**, which owns the filter row the search bar sits above and the Archived screen
  whose search icon opens search. Item 17 comes first in the build order.

## Questions for the owner

1. **The search bar's own-avatar chip.** The Chats mock shows the owner's avatar at the end of the search bar; in
   WhatsApp-like apps it opens Settings, which is item 28. Leave it off until item 28, as spec 015 left it?
   Recommendation: leave it off; item 28 adds it with somewhere to go.
   **Answer (owner, 2026-12-22):** leave it off until item 28.
2. **What Photos covers.** Photos only, or photos and videos (and GIFs), as the media viewer and DESIGN MediaDocs
   group them? Recommendation: photos, videos and GIFs.
   **Answer (owner, 2026-12-22):** photos, videos and GIFs.
3. **When message hits start.** From two characters (one matches almost everything), or from the first?
   Recommendation: two.
   **Answer (owner, 2026-12-22):** from two characters.
4. **Back from a chat opened from search.** Return to expanded search with the query and scroll kept, or to the
   chat list? Recommendation: back to the search.
   **Answer (owner, 2026-12-22):** back to the search, as it was left.
5. **EGM review of this spec** (CLAUDE.md, the cycle, step 4): install the EGM add-on for this thread session and
   run it here, run it in your own session, or skip it? Recommendation: install it here for this session; it needs
   your yes to install.
   **Answer (owner, 2026-12-22):** install it for this thread session and run it here.

The EGM review raised three more, answered together with its fixes:

- **EGM 1, Unstar timing.** Send the unstar when the snackbar closes, so Undo sends nothing? Recommendation: yes.
  **Answer (owner, 2026-12-22):** yes.
- **EGM 2, exact case.** Add a line to the fork change so the query keeps its case? Recommendation: yes.
  **Answer (owner, 2026-12-22):** yes.
- **EGM 3, the date button with an empty field.** That day's messages become the hits, in place of a jump to the
  next day with messages? Recommendation: yes.
  **Answer (owner, 2026-12-22):** yes.

## Revisions

- 2026-12-22: the EGM review's fixes and the owner's three answers on it (unstar timing, exact case, the date
  button with an empty field).
- 2026-12-22: the message case rule and AC-5 corrected while writing the plan ("ÉCLAIR" does find "éclair"; only a
  small non-English letter misses its capital), owner's answer 1 on the plan.
- 2026-12-22: from the plan's EGM review, owner's yes to both: opening an old message loads in one step of up to
  2000 messages, not a chain; one character under a scope shows what an empty field shows (AC-4, AC-11 and "Risks
  and limits" updated).
- 2026-12-25: from plan part 2, owner's yes: the search bar comes back on any scroll down; a tap on a chat's own
  Starred screen moves the chat under it to the message ("Opening a chat at a message").
- 2026-12-25: "Opening a chat at a message" now states the words for a target that cannot be read, the owner's
  answer 2 on plan part 1, which the plan already used.
