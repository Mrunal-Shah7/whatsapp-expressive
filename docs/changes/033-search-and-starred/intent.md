# Intent: search and starred messages

**Status:** Accepted (owner, 2026-12-22)
**Triage:** [TR-060](../../triage.md) · **Raised by:** Owner · **Written:** 2026-12-22 by Claude, with the owner
**From:** [PRD §9.2](../../../PRD.md#92-chat-list-chl) F-CHL-4, F-CHL-12; [PRD §9.11](../../../PRD.md#911-organization-search-starred-pinned-labels-archive-org)
F-ORG-1, F-ORG-2; DESIGN §6 (Search, Selection toolbar, Candidates for later items), §11 "ChatsSearch", "ChatSearch",
"Starred", `screens/ChatsSearch-*.png`, `screens/ChatSearch-*.png`, `screens/Starred-*.png`
**Build order:** 18

<!-- Status becomes: Accepted (owner, YYYY-MM-DD) | Rejected (owner, date): reason | Superseded by change NNN.
     Why and for whom. No solution design, no file names. -->

## Problem

ZapFast cannot find anything. The chat list has no search, so a chat far down the list is found only by scrolling,
and an old message (an address, a link someone sent, a document from last month) is found only by opening the
right chat and scrolling back. A long conversation has no search either. Messages starred on the primary phone are
kept in ZapFast's archive, but there is no screen that lists them.

The core already does the work. It searches every chat's message text, captions, file names, poll questions,
contact names and places (`SearchMessages`, answered by `SearchHits`, newest first, at most 50); it searches one
chat, optionally inside a day range (`SearchChatMessages`, answered by `ChatHits`, which says when there were more);
it lists the starred messages, newest star first, with locked chats and deleted messages left out (`LoadStarred`,
`StarredList`), stars and unstars (`SetStar`, `StarChanged`), and loads a chat's history from a given message
(`LoadUntil`). None of these cross the bridge yet (`rust/zapfast-ffi/src/map.rs`). Two things the PRD asks for the
core does not do as it stands: the global search does not leave out locked chats (ZapFast desktop filters them
after the answer comes back), and nothing lists photos, links or documents across all chats, which the scope chips
(F-CHL-12) need; the core lists them one chat at a time only (`ListChatShared`).

The PRD's words:

> **F-CHL-4** (P0): Search: an M3E SearchBar that expands to full screen and finds chats, contacts and message hits
> (core `SearchMessages`), with highlighted matches. Tapping a message hit opens the chat at that message.
>
> **F-CHL-12** (P1): Expanded search has scope chips: All, Photos, Links, Docs.
>
> **F-ORG-1** (P0): Global search as in F-CHL-4; in-chat search with up/down navigation through hits (core
> `SearchChatMessages`).
>
> **F-ORG-2** (P0): Starred messages: a global list and a per-chat list; tapping jumps to the message.

## Proposed outcome

- **Search from the chat list.** A search bar at the top of Chats expands to full screen (DESIGN ChatsSearch). As
  the owner types, it shows the chats whose names match, then the messages that match, each with a two-line snippet
  and the matched words in bold `primary`. Scope chips (All, Photos, Links, Docs) narrow the message hits to that
  kind. A tap on a chat opens it; a tap on a message hit opens the chat at that message, briefly highlighted. Back
  closes the search and returns to the chat list as it was.
- **Search inside a chat.** From the conversation, Search replaces the top bar with a search field (DESIGN
  ChatSearch). Matches are highlighted in the bubbles, the current one ringed; a floating toolbar says "4 of 5" and
  moves up and down through them, loading older history as needed. A date button limits the search to a day.
  Closing the search leaves the owner where the last hit was.
- **Starred messages.** A Starred screen lists every starred message, newest star first, as cards with the sender,
  the chat and the date over the original bubble (DESIGN Starred), with its own search. A per-chat list shows only
  that chat's. A tap opens the chat at the message. A star made or removed on the primary phone shows up here
  without a refresh.
- **Nothing private leaks into search.** Locked chats (F-SEC-3, item 23) stay out of the results and the starred
  list once locking exists.

The owner would notice it the first time they type a few letters of an old address and land on the message that
held it, inside the right chat.

## Affected users and systems

- **Users:** the owner, on the OnePlus Nord CE 4 and the Moto, finding chats and old messages, and reading what
  they starred.
- **Modules:** [02 Chat list](../../system-review/02-chat-list-and-organization.md) (the search bar and the
  expanded search, the Starred screen), [03 Conversation](../../system-review/03-conversation-and-messaging.md)
  (in-chat search, opening a chat at a message, the highlight), [10 Platform](../../system-review/10-platform.md)
  (the bridge's new commands and events), and possibly [04 Media](../../system-review/04-media-voice-and-expressions.md)
  (thumbnails in the Photos scope and in starred photo messages, drawn with item 12's media).
- **Outside systems:** none new. Search reads the local archive only and sends nothing to WhatsApp. Unstarring,
  if the owner wants it here (question 2), changes a real star on the account and syncs to the phone.

## Constraints

- **Documents now, build later** (owner, 2026-12-22): only the intent, spec and plan are written now. Nothing is
  built in this environment. The build waits until the Material 3 Expressive overhaul is done, and happens in the
  owner's own Claude Code session.
- **Built on the overhaul.** Search changes the two screens the overhaul is reworking: the Chats top bar and its
  collapsing title (step 3b, TR-053, change 026) and the conversation's top bar (step 3a, TR-052, change 025). It
  uses step 2a's components (merged, change 023) and step 2b's colours (TR-051, change 024, in progress). DESIGN §6
  leaves two choices to this item: docked or floating toolbar for ChatSearch, and whether to use `AppBarWithSearch`
  (also item 21's). The plan is written once 3a and 3b have merged, so it builds on their top bars rather than
  guessing.
- **What items 13, 14 and 15 already decided** (documents merged): item 15's plan adds a shared name match (case and
  accent blind) for its chat picker, which this item reuses for chat names rather than writing a second one,
  whichever is built first. Item 13 (media send) and item 14 (voice notes) change no search or starred behaviour;
  their messages show in hits and starred cards through the same message rows (a voice note as "Voice message,
  0:12", a photo with its thumbnail). All three add bridge commands and events, as this item does: ordinary
  rebases, not design clashes.
- **Items written in parallel** (2026-12-22): item 16 (message notifications) has no overlap expected beyond the
  bridge's event list. Item 17 (chat-list actions and organization) shares the top of the chat list: its filter
  row (All, Unread, Favorites, Groups, labels) sits under this item's search bar, and its Archived folder decides
  how archived chats appear (question 5). The search scope chips are this item's, not item 17's filters. Neither
  item edits the other's files; the later one to be built rebases.
- **Items not yet started that meet this one:** item 11 (message actions) owns starring from the conversation, the
  quote tap that jumps to a message, and the selection toolbar; opening a chat at a message is needed by both, so
  whichever is built first adds it and the other reuses it. Item 21 (contacts) owns the contact list and contact
  info, where the per-chat starred list is reached from in DESIGN; item 28 (settings) owns the Settings › Starred
  row. Question 1 asks how these screens are reached before then.
- **Locked chats** (item 23) must stay out of search and the starred list. The core's starred list already leaves
  them out; the global search does not, so this item leaves them out on the app side, or by a fork change
  (question 3).
- **What must not change:** the chat list and the conversation as items 7 to 15 and the overhaul leave them, apart
  from the search entry points; the layering rules (TRD §6.2); no new permission.
- Bundle any fork change into one fork pull request and move the core once (CLAUDE.md "Resources and disk").
- Search queries, hits and starred text never go into logs, fixtures, screenshots or commits (PRD F-SEC-8). Tests
  and screenshots use DESIGN §12 sample data only.
- Hands-on checks read the owner's real archive. Searching sends nothing. An unstar changes the real account, so it
  runs only on messages in chats the owner names for that run (CLAUDE.md "Safety").

## Open questions

For the owner, in one message. Each has a recommendation.

1. **How Starred is reached** before Settings (item 28) and contact info (item 21) exist. Recommendation: a
   "Starred messages" entry in the Chats top bar's menu for the global list, and one in the conversation's menu for
   that chat's list; items 21 and 28 add their rows later and these stay.
   **Answer (owner, 2026-12-22):** yes.
2. **Unstar from the Starred screen.** Starring from the conversation is item 11. Let the owner unstar here (long
   press a card, then Unstar), or keep this screen read-only until item 11? Recommendation: unstar here; the
   command has to cross the bridge for the list anyway, and item 11 reuses it.
   **Answer (owner, 2026-12-22):** yes.
3. **Scope chips and the 50-hit limit.** The core returns at most 50 message hits and cannot filter by kind, so
   Photos, Links and Docs could only narrow those 50, and an older photo would be missed. Make one small fork change
   (filter by kind, say when hits were cut, leave out locked chats), or narrow the 50 on the app side?
   Recommendation: the fork change, bundled into one fork pull request from the owner's computer; the app side shows
   "More results: refine your search" when the core says hits were cut.
   **Answer (owner, 2026-12-22):** yes.
4. **Contacts in search.** F-CHL-4 finds contacts too. Show contacts who have no chat yet in a "Contacts" section,
   where a tap starts a chat with them (through item 15's open-a-chat command), or leave contacts to item 21?
   Recommendation: show them here; the contact list already crosses the bridge.
   **Answer (owner, 2026-12-22):** yes.
5. **Archived chats in search.** Include archived chats and their messages in results, marked "Archived", or leave
   them out? Recommendation: include them, as WhatsApp does; item 17 owns the Archived folder itself.
   **Answer (owner, 2026-12-22):** yes.
6. **In-chat search toolbar** (DESIGN leaves it to this item): floating, as the ChatSearch mock shows, or docked at
   the bottom? Recommendation: floating, as in the mock, matching the selection toolbars.
   **Answer (owner, 2026-12-22):** yes.
7. **The date button** in in-chat search. Include the day picker now (the core already searches a day range), or
   leave it for later? Recommendation: include it.
   **Answer (owner, 2026-12-22):** yes.
8. **Hands-on checks.** Searching reads the real archive and sends nothing. Which chats may be used for an unstar
   check? Recommendation: the owner's "You" chat and the contact chat already named for items 13 to 15.
   **Answer (owner, 2026-12-22):** yes.

## Revisions

None.
