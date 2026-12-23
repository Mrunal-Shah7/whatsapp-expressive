# Spec: the Updates tab and channel feeds

**Status:** Draft
**EGM review:** running (spec question 5, owner's yes 2026-12-23)
**Triage:** [TR-067](../../triage.md) · **Intent:** [intent.md](intent.md) · **Written:** 2026-12-23
**From:** [PRD §9.12](../../../PRD.md#912-updates-tab-upd) F-UPD-1, F-UPD-2, F-UPD-4, F-UPD-5;
[PRD §11.5](../../../PRD.md#115-updates), [§8](../../../PRD.md#8-information-architecture-and-navigation);
TRD §5.3 (the "Channels" row); [DESIGN](../../design/DESIGN.md) [§11](../../design/DESIGN.md#11-per-screen-specifications)
"Updates" and "Channel", §15 rows 43 and 44, `screens/Updates-*.png`, `screens/Channel-*.png` ·
[build order](../../README.md#build-order) item 24
**Modules:** [07 Updates](../../system-review/07-updates.md),
[03 Conversation and messaging](../../system-review/03-conversation-and-messaging.md),
[04 Media, voice and expressions](../../system-review/04-media-voice-and-expressions.md),
[10 Platform](../../system-review/10-platform.md)

<!-- Status becomes: Accepted (owner, YYYY-MM-DD) | Superseded by change NNN.
     EGM review becomes the result line written by the egm-gate skill, or: skipped (role, YYYY-MM-DD): reason.
     It must be one of those two before the status is Accepted.
     Behaviour as a user or caller sees it. How to build it belongs in plan.md. -->

## Summary

The Updates tab lists the WhatsApp channels the owner follows, newest post first, with search and the All, Unread
and Muted filters. A tap opens a channel's feed: its posts drawn by the conversation's own renderer, read-only, with
view counts and reaction counts, older posts loaded from WhatsApp on scrolling up, and a bell that mutes or unmutes
the channel. The channel's menu shares its link or unfollows it. Opening a channel marks it read here and on the
phone, and the Updates item in the nav bar shows a dot while an unmuted channel has unread posts. With no channel
followed, the tab says channels are followed from the phone.

## Words used here

- **From [spec 019](../019-media-receive/spec.md#words-used-here):** the owner, the core (the Rust engine ZapFast
  runs on), the fork (the owner's copy of the core), the bridge (what passes commands and events between the core and
  the Android app), the fake core (the bridge's stand-in in tests), the primary phone, this device, the viewer (item
  12's full-screen photo and video viewer). **The local database** is the core's store of chats and messages on this
  device (spec 032's word).
- **From [spec 015](../015-chat-list/spec.md):** a row's preview and time rules. **From
  [spec 016](../016-conversation/spec.md):** the renderer (the conversation's bubbles, date pills, meta line, link
  previews and its "edited" and "This message was deleted" words). **From
  [spec 032](../032-chat-list-actions/spec.md#words-used-here):** connected (the core's link state is Connected or
  Syncing).
- **A channel** is a WhatsApp channel (WhatsApp's own word; the core and its library call it a newsletter). A channel
  is **followed** when WhatsApp's server lists it among the owner's channels. Its **posts** are its messages. This
  spec never means Android's notification channels.
- **A channel's details** are what WhatsApp's server says about it: its follower count, whether it is verified, its
  link (from its invite code) and the owner's role in it (follower, admin or owner).
- **A post's counts** are its view count and its reaction counts (each reaction's emoji with how many people
  reacted with it). Poll posts also have vote counts.
- **The feed** is a channel's screen (DESIGN Channel). **Updates** is the tab (DESIGN Updates).
- **A short count** writes a number as WhatsApp does: up to 999 as it is ("412"); from 1,000 with one decimal and
  "K" below 100,000 ("1.2K", "12.4K"), whole above ("124K"); from 1,000,000 with "M" the same way ("1.2M", "124M");
  a trailing ".0" is dropped ("2K"); numbers are cut, never rounded up ("12,480" is "12.4K").
- **ZapFast desktop** is the core's own desktop app. Where this spec follows it, it says so.
- **Numbering.** A build-order item is a row of [the build order](../../README.md#build-order); its documents are a
  numbered change under `docs/changes/`, with a triage row (TR-nnn). Items used here: item 9 the conversation (spec
  016), item 11 message actions, item 12 media viewer (spec 019), items 13 and 14 media send and voice notes, item 15
  share and links (spec 030), item 16 notifications (spec 031), item 17 chat-list actions (spec 032), item 18 search
  (spec 033), items 19 and 20 stickers and polls, item 21 contacts (spec 036), item 22 groups, item 23 privacy, item
  31 P2 items. **Step 3a** and **step 3b** are [change 020](../020-expressive-overhaul/spec.md)'s conversation step
  (TR-052, change 025) and chat list and shell step (TR-053, change 026).

## Decisions taken from the intent

- Older posts are fetched from WhatsApp when a feed opens and when the owner scrolls up, through this item's fork
  change (intent question 1).
- Follower counts, the verified badge, view counts and reaction counts are shown, as short counts; reaction counts
  change live while a feed is open (intent question 2).
- The feed is read-only: reaction pills and poll results are shown and are not tappable (intent question 3).
- Mute is on or off, with no time (intent question 4).
- Unfollow is in the feed's menu with a confirmation; following stays on the phone (intent question 5).
- The share button shares the channel's link through Android's share sheet (intent question 6).
- Updates' menu: "Mute all channels" and "Unmute all channels". The feed's menu: "Share channel link" and
  "Unfollow". No channel info screen (intent question 7).
- Search finds channels by name only (intent question 8).
- Opening a feed marks the channel read, here and on the phone; the nav bar's Updates item shows a dot while an
  unmuted channel has unread posts; channels never notify (intent question 9, item 16).
- The empty state (F-UPD-4) is built here, moved from item 31 (intent question 10).
- Voice notes, stickers and polls in posts show the same labelled placeholders as in chats until items 14, 19 and
  20 are built; media download by the same automatic rule as chats (intent question 11).
- Hands-on runs follow AC-24 (intent question 12).

## Slices

The plan may build these one after another; each works without the next. (Slices are not the plan's part 1 and
part 2, which split bridge and data work from screens.)

- **Slice A, Updates:** the tab with its rows, filters, search, menu, empty state and the nav bar's dot. Rows use
  the details and counts once slice C has them; before slice C, rows show no badge.
- **Slice B, the feed:** the feed with the posts the local database holds, read state, the bell, the menu, the
  bottom bar and the share button.
- **Slice C, the fork change:** older posts, the details, the counts and their live changes.

## What will change

### Which channels are shown (slice A)

- Updates lists the followed channels: those in the server's latest list. Until a list has arrived since ZapFast
  started, it lists every channel the local database holds that the owner has not left (the core marks a channel
  left when it is unfollowed). A channel unfollowed on the phone leaves Updates at the next connection.
- The chat list keeps leaving channels out (spec 015, item 17); global search keeps leaving their posts out (item
  18). Nothing in Chats changes.
- An unfollowed channel's stored posts stay in the local database and are not shown, as the core does today
  (`finish_leave` keeps a left chat's history); following it again on the phone brings it back with them.

### Updates (slice A; F-UPD-1, F-UPD-5; DESIGN Updates)

- **Title row:** the large title "Updates" (step 3b's large title) with two trailing tonal icon buttons, Search
  (`search`) and More (`more_vert`).
- **Filters:** step 3b's connected toggle group, "All", "Unread", "Muted"; "All" on each start. Unread lists the
  channels with unread posts, muted or not. Muted lists muted channels.
- **Section header:** "Channels you follow", shown when at least one row is.
- **Rows** (one per channel, newest post first; a channel with no post goes last, A to Z by name):
  - the channel's picture in a rounded square (radius 18), initials while loading or when it has none (item 21's
    fetch, which already covers channels);
  - the name, cut with "…" at one line, then the `verified` badge (filled, `primary`) when the channel is verified;
  - the time of the last post, by spec 015's rule ("09:12", "Yesterday", "Mon", a short date), in `primary` when
    the channel has unread posts;
  - the last post's preview, one line, by spec 015's preview rule ("📷 Photo", a caption, the text, "This message was
    deleted"); no sender name; empty when the channel has no post;
  - at the end of the second line, a dot (`primary`) when the channel has unread posts, else `notifications_off` when
    it is muted. A muted channel with unread posts shows the dot. No unread number.
- **A tap** on a row opens its feed. Long press does nothing in this item.
- **Live:** new posts, mute changes, details and pictures update the rows in place; the order follows the newest
  post. A burst of changes redraws the list at most once a second, keeping the scroll.
- **Filter with nothing in it:** "No unread updates" (Unread) or "No muted channels" (Muted), in the list's place.

### Search (slice A; F-UPD-5)

- Search turns the title row into a search field, "Search channels", with a back button; the filters stay and
  apply to the results.
- Matching is item 15's shared name match, as item 18 uses it: the name contains the search text, compared case- and
  accent-blind ("report" and "RÉPORT" find "Trail Report"). Posts' text is not searched (intent question 8).
- No match: "No channels found". Back or the system back empties the field and leaves search.

### Updates' menu (slice A; intent question 7)

- **"Mute all channels"** shown when any followed channel is unmuted; mutes each unmuted one.
- **"Unmute all channels"** shown when any followed channel is muted; unmutes each muted one.
- Each needs a connection (item 17's rule for mute): not connected, it changes nothing and says "Connect to WhatsApp
  to mute channels" (or "unmute"). Connected, the icons change at once; a channel the server refuses goes back to
  its old state, and "Couldn't change 1 channel. Try again." (or "{n} channels") shows once for the whole run.
- With no channel followed, the menu is not shown.

### Empty state (slice A; F-UPD-4, intent question 10)

- With no followed channel (after the server's list, or before it with none stored): the section header and filters
  are not shown; in their place a `campaign` icon and **"Follow channels from WhatsApp on your phone, and they show
  up here."** Search is not shown.

### The nav bar's dot (slice A; intent question 9)

- Step 3b's nav bar shows a small dot (no number) on Updates while any followed, unmuted channel has unread posts.
  It goes when they are read or muted. Muted channels never light it. Channels never notify (spec 031).

### The feed (slice B; F-UPD-2; DESIGN Channel)

- **Top bar** (step 3a's conversation top bar): back; the channel's picture as a rounded square; the name and the
  `verified` badge; under it **"{short count} followers"** ("12.4K followers", "1 follower"), or nothing until the
  details are known; then the **bell** and **More**. The header itself is not tappable (no channel info screen).
- **Posts:** the renderer in read-only mode. Every post is an incoming bubble at 90% of the width, with no sender
  name, the date pills, the meta line's time and "edited", link previews (item 15's previews), photos and videos
  (tap opens the viewer; download by the chats' automatic rule), documents, and "This message was deleted" for a
  post the channel removed. Voice notes, stickers and polls show the chats' labelled placeholders until items 14, 19
  and 20; once item 20 is built, a poll shows its results and vote counts, not votable.
- **View count:** before the time in the meta line, `visibility` and the short count ("8.1K"), on every post that
  has a view count (spec question 3). None when the count is not known.
- **Reaction pills:** item 11's pill under the bubble, one pill per post, listing up to three emojis with their short
  counts, most reacted first, joined by " · " ("👍 412 · ❤️ 96"). A post with no reactions has no pill. Pills are not
  tappable.
- **Not in the feed:** swipe to reply, selection, long-press actions and the composer. Item 11 decides later whether
  posts get Copy or Forward.
- **Bottom bar:** a read-only pill with `campaign` and **"Only admins can post"**, and beside it the **share
  button** (`share`, `secondaryContainer`). In a channel the owner runs (role admin or owner), the pill says **"Post
  from WhatsApp on your phone"** (spec question 4). With no link known, the share button is not shown.
- **Opening:** the feed opens at the first unread post with the unread divider (spec 016), or at the newest post.
  The core then fetches the channel's newest page from WhatsApp (slice C), which adds missed posts and refreshes the
  counts; the scroll position is kept while it lands.
- **Live:** new posts arrive at the bottom as in a chat (spec 016's rule for the scroll position and the "new
  messages" button). While the feed is on screen, reaction counts (and poll votes) change as WhatsApp reports them.
  View counts change when a page is fetched again (WhatsApp does not push them).

### Older posts (slice C; intent question 1)

- Scrolling to within a screen of the oldest shown post asks the core for the next older page from WhatsApp.
  A small progress indicator shows at the top while it loads; posts land above with the position kept.
- When WhatsApp has no older post, nothing more is asked in that visit and the top shows the oldest post with its
  date pill.
- **Failure:** "Couldn't load older posts" with a "Try again" button at the top. **Not connected:** what the local
  database holds is shown; at the top, "Connect to WhatsApp to load older posts". It asks again once connected and
  still at the top.
- **A feed with nothing stored, not connected:** "Connect to WhatsApp to see this channel's posts" in the middle.
- Fetched posts are kept in the local database like live ones, so they show offline next time. They never raise
  the unread count and never notify.
- How far back WhatsApp answers is the server's choice; the build records what it saw (AC-24).

### Read state (slice B; intent question 9; spec question 1)

- Opening the feed marks the channel read in the local database, at once, and syncs the read mark to the phone
  (the core's chat read mark, as in chats). Posts arriving while the feed is on screen are read at once. Not
  connected, the mark shows here at once and reaches the phone on the next connection (item 17's rule for mark
  read).
- ZapFast sends no per-post receipts to the channel, so it does not add to a post's view count (spec question 1).

### Mute (slice B; intent question 4)

- The bell shows `notifications` (not muted) or `notifications_off` (muted). A tap mutes or unmutes at once, on
  WhatsApp's server and in the phone's settings (the core's channel mute), with the snackbar **"Channel muted"** or
  **"Channel unmuted"**.
- Not connected: nothing changes and **"Connect to WhatsApp to mute this channel"** (or "unmute") shows. Refused or
  failed: the bell goes back and **"Couldn't change this channel. Try again."** shows.
- A mute made on the phone shows here at the next list or mute update.

### The feed's menu (slice B; intent questions 5, 6, 7)

- **"Share channel link":** opens Android's share sheet with the link `https://whatsapp.com/channel/{invite code}`
  and the channel's name as the subject. Not shown with no link known. The share button does the same.
- **"Unfollow":** a dialog, title **"Unfollow {name}?"**, text **"You'll stop getting its updates on all your
  devices. You can follow it again from WhatsApp on your phone."**, buttons **"Cancel"** and **"Unfollow"**.
  - Unfollow needs a connection: not connected, the dialog is not opened and **"Connect to WhatsApp to unfollow"**
    shows.
  - On Unfollow: a progress indicator in the dialog's button; when the server agrees, the feed closes, Updates shows
    without the channel, and **"Unfollowed {name}"** shows. Refused or failed: the dialog closes, the feed stays and
    **"Couldn't unfollow. Try again."** shows. No answer in 20 seconds counts as failed; a late success still
    removes the channel.
  - Unfollowing is real on the account: the phone stops following too.

### Accessibility

- A row reads: name, "verified" when it is, "unread updates" or "muted", the preview, the time. Its click label is
  "Open channel".
- The bell reads "Mute channel" or "Unmute channel"; the share button "Share channel link"; More "More options".
- A view count reads "{n} views" with the full number ("8,124 views"); a pill reads each reaction in full ("412
  reactions 👍, 96 reactions ❤️"); the follower line reads the full number when known.
- The nav bar's Updates item reads "Updates, new updates" while the dot shows.
- Search's field, the filters and the dialog follow step 3b's and item 17's patterns. Touch targets are at least
  48 dp.

### Bridge (module 10)

What a caller sees; the plan says how.

- The chat event (or a new channel event) passes followed channels to Updates, separate from the chat list, each
  with its name, picture state, mute, unread count, last post, whether it is followed, and its details once known.
- Channel posts cross the bridge to the feed like a chat's messages (the bridge's `shown` filter keeps leaving them
  out of chats), each with its counts once known.
- Commands: mute and unmute a channel (item 17's `SetMuted` reused, with no time); mark read (spec 016's, reused);
  unfollow (the core's `LeaveGroup`, reused by item 22 for groups) with a result; fetch a channel's newest or older
  page; watch and stop watching a channel's counts; fetch a channel's picture (item 21's `FetchAvatar`).
- Events: a page's result (posts added, no older posts, failed, not connected); a post's counts changed; a channel's
  details; the unfollow result.
- The fake core does each of these, including no older posts, failure, not connected, an unfollow refused and late,
  a channel the owner runs, a channel with no link, and counts in the millions.

### The fork change (slice C; intent questions 1, 2, 6; spec questions 1 and 2)

One fork pull request, one move of the core's pointer. What it adds, as a caller sees it:

- **Details:** the core keeps each followed channel's follower count, verification, invite code and the owner's role
  from the list it already asks for at each connect, and passes them in an event.
- **Pages:** a command to fetch a channel's newest page, or the page older than a post; the core stores the posts it
  did not have, with each post's server number and counts, and answers with the result. Edited and removed posts in a
  page update the stored ones.
- **Counts:** the core keeps each post's view, reaction and vote counts, updates them from each page, and while a
  feed is watched asks WhatsApp to push count changes, renewing the request until the feed stops watching. Live posts
  keep their server number, so their counts can be matched.
- **Read:** marking a channel read syncs the read mark and sends no per-post receipts (spec question 1).
- **Catching up** (spec question 2): only if the build finds that posts missed while ZapFast was offline do not
  arrive by themselves.
- **Media:** the build checks that the core's download handles a channel's media, which WhatsApp does not encrypt
  end to end; the library supports it. If the core's download does not, the fix goes in the same pull request.
- Nothing else changes for ZapFast desktop: it keeps its own behaviour, and the new commands are ones it does not
  send.

## What will not change

- **Chats:** the chat list, its filters and global search keep leaving channels out (items 9, 17, 18).
- **Notifications:** channels never notify (spec 031).
- **The renderer in chats** (step 3a): read-only mode is a setting of the feed; chats behave as before.
- **Following a channel, finding channels, Status, posting, reacting and voting:** not offered (PRD §7.3, §16;
  intent question 3). Channel links in messages open the browser, as today (spec 030).
- **Channel info:** no screen; the header is not tappable.
- **Forwarding or copying a post:** item 11's later choice.
- **The voice mini player** above the nav bar on Updates (DESIGN Updates): item 14's; this item leaves it room.
- **Permissions:** none added. **Settings:** none added.

## Rules and edge cases

- **Order:** newest post first by its time; equal times by channel id. A channel whose only post was removed keeps
  that post's time.
- **Names:** a channel with no name yet shows "Channel" (initials "C") until the server's list names it; the core
  already fills names from the list.
- **Long names** are cut with "…" in rows and in the top bar; the badge stays visible.
- **Counts unknown** (before the first page or list): no follower line, no view count, no pills; never "0
  followers".
- **0 followers** cannot happen for a followed channel; if the server says 0, the line is not shown.
- **A post with more than three emojis** shows the three most used; equal counts keep the server's order.
- **A removed post's counts** are not shown.
- **A channel the owner runs:** the same read-only feed; the pill words change (spec question 4). Posting stays on
  the phone.
- **A suspended or deleted channel** (the server's state is not active): the row stays while the server lists it;
  the feed shows what is stored and no older posts.
- **Two devices:** a mute or read made on the phone shows here at the next update; one made here shows on the phone.
- **Unlink:** the channels, posts, counts and details go with the account's data, as today.
- **Rotation and process death:** the filter, search text and the feed's scroll position are kept.
- **Logs** never contain a channel's id, name, link, invite code, post text or counts (PRD F-SEC-8).

## Alternatives considered

- **Show channels in the chat list** under a Channels filter, as ZapFast desktop does: PRD §8 and §11.5 put them on
  Updates, and items 9 and 17 already leave them out of Chats.
- **No fork change:** the feed would hold only posts that arrived live, with no counts, badge or link (intent
  question 1).
- **Fetch counts for every channel at connect:** many requests on each connect for numbers seen only in a feed;
  counts are fetched when a feed opens instead.
- **Send view receipts** as the phone does: the owner's views would count twice when they also read on the phone,
  and the core has no tested path for them (spec question 1).
- **A channel info screen** with description and follower list: not in DESIGN; the top bar and menu cover the
  intent's needs (intent question 7).
- **Search posts' text:** posts can be many and are not the owner's messages; item 18 leaves them out too (intent
  question 8).

## Risks and limits

- **Unfollow is real** on the account and cannot be undone from ZapFast; following again is on the phone. Limited by
  the dialog and by hands-on runs on a channel the owner follows for that run (AC-24).
- **Mute is real** on the server and the phone; hands-on runs put it back.
- **WhatsApp's rate limits:** each feed opening fetches one page and each scroll up one more; the count watch renews
  while a feed is on screen only and stops when the app leaves the screen. The plan sets the page size and the
  renewal from what the library reports.
- **How far back:** WhatsApp decides how many old posts it returns; the build records it.
- **Posts missed while offline:** whether WhatsApp delivers them on reconnection is not known; the build checks it
  (spec question 2). Until then a row's preview can lag until its feed is opened.
- **Counts go stale:** view counts change only when a page is fetched; a closed feed shows the last known numbers.
- **Channel media** downloads without end-to-end encryption, by WhatsApp's design; the integrity check (the file's
  hash) still applies.

## Acceptance criteria

| ID | When | Then | Checked by |
|---|---|---|---|
| AC-1 | Updates with 0, 1 and 40 followed channels; before the server's list with some stored; a channel left on the phone, then a connection | Rows newest post first, channels with no post last A to Z; the empty state at 0; stored channels before the list; the left one gone after the list | View model test on the fake core; screenshot tests light and dark |
| AC-2 | Rows: verified, not; unread muted, unread unmuted, read muted, read; a removed last post; a photo post; no post; a 120-character name | Badge; dot, dot, `notifications_off`, nothing; previews by spec 015's rule; time in `primary` when unread; name cut, badge kept | Screenshot tests light and dark; unit test |
| AC-3 | Filters All, Unread, Muted, each with matches and with none; with search text | The listed channels; "No unread updates", "No muted channels"; filters apply to results | View model test |
| AC-4 | Search "report", "TRAIL", an accented name, a word inside a post, no match; back | Names containing the text, case- and accent-blind; posts not searched; "No channels found"; field emptied and search left | View model test |
| AC-5 | Updates' menu with all muted, none, mixed; each item connected, not connected, one channel refused | Only the items that apply; all change at once; connection words; the refused one goes back and "Couldn't change 1 channel. Try again." once | View model test on the fake core |
| AC-6 | The nav dot: an unmuted channel gets a post; it is read; a muted one gets a post; a mute while unread | Dot on; off; no dot; off | View model test; screenshot test |
| AC-7 | Open a feed with unread posts, with none, with nothing stored connected and not connected | Opens at the unread divider or the newest post; newest page fetched; "Connect to WhatsApp to see this channel's posts" | View model test on the fake core |
| AC-8 | The top bar with details known, unknown, 1 follower, 12,480, 1,250,000; verified; the header tapped | "12.4K followers", nothing, "1 follower", "12.4K", "1.2M"; badge; no action | Unit test of the short count; screenshot test |
| AC-9 | Posts: text, photo, video, document, link preview, edited, removed, voice note, sticker, poll | Renderer bubbles at 90% width, no sender names; viewer for photo and video; placeholders for the last three until their items; "edited" and the removed line | Screenshot tests light and dark; UI test |
| AC-10 | View counts: known on a text and a media post, unknown | `visibility` and the short count before the time on both; none | Screenshot test |
| AC-11 | Reaction pills: none, one emoji, five emojis with ties; a removed post with counts | No pill; "👍 412"; three most used, ties in the server's order; no pill | Unit test; screenshot test |
| AC-12 | Swipe, long press, tap a pill, tap a poll option | Nothing happens | UI test |
| AC-13 | Scroll up: older page arrives; no older; failure then Try again; not connected then connected | Posts above, position kept; no more requests that visit; "Couldn't load older posts" then the page; the connect line, then the page once connected | View model test on the fake core |
| AC-14 | Fetched pages | Stored; shown offline next time; unread count unchanged; no notification | Repository test on the fake core; Rust test in the fork |
| AC-15 | Live: a new post while the feed is open, scrolled to the bottom and scrolled up; reaction counts change; the feed leaves the screen | Spec 016's scroll rules; counts change in place; watching stops | View model test on the fake core; Rust test in the fork |
| AC-16 | Read: open a feed connected and not connected; a post arrives while open | Read here at once; the read mark reaches the phone, on connection when offline; no per-post receipt sent | Repository test; Rust test in the fork |
| AC-17 | The bell connected, not connected, refused | Icon changes at once with "Channel muted" or "Channel unmuted"; connection words, nothing changes; goes back with the failure words | View model test on the fake core |
| AC-18 | Share with a link, without one | Share sheet with the link and name; button and menu item not shown | UI test |
| AC-19 | Unfollow: Cancel; Unfollow agreed, refused, failed, no answer in 20 s then late success; not connected | Nothing; feed closes, row gone, "Unfollowed {name}"; feed stays with the failure words; same, then the row goes; connection words, no dialog | View model test on the fake core |
| AC-20 | A channel the owner runs; a suspended channel | "Post from WhatsApp on your phone"; stored posts, no older ones | Screenshot test; view model test |
| AC-21 | The bridge on sample data | Followed channels reach Updates and never the chat list; posts reach the feed and never a chat; every new command reaches the core; each event maps; `Debug` printing shows no id, name, link, invite code, text or count | Rust unit tests in `zapfast-ffi` |
| AC-22 | The fork change | Details kept from the list; pages stored with server numbers and counts, edits and removals applied; the watch renews and stops; live posts keep their server number; no receipts for channels; desktop behaviour unchanged | Rust tests in the fork; the core's own test suite in CI |
| AC-23 | Rotation and process death on Updates with a filter and search text, and in a feed scrolled up; TalkBack on rows, the bell, pills and counts | All kept; each reads its listed words | UI test; TalkBack check on the phone |
| AC-24 | Hands-on on the owner's phone (intent question 12) | Read any followed channel: rows, feed, older posts to the end (how far back recorded), counts, live reactions, media in the viewer, read mark on the phone; mute and unmute one channel the owner names, put back; unfollow one channel the owner follows for the run, followed again on the phone after; whether missed posts arrive after being offline recorded; no channel name or post in kept screenshots | The owner's session, recorded in `build.md` |
| AC-25 | Logs during each action | No id, name, link, invite code, post text or count | Unit tests of `toString`s; logcat on the phone |

## Concerns

- **DESIGN Updates** draws the voice mini player above the nav bar: item 14 owns it. It shows no search field, empty
  state or menu entries; this spec adds them from PRD F-UPD-4, F-UPD-5 and intent question 7. **DESIGN Channel**
  draws a view count only on the media post; this spec shows it on every post that has one (spec question 3). The
  plan updates DESIGN §11's two lines to match.
- **PRD F-UPD-4** moves from item 31 to this item (owner, 2026-12-23); `docs/README.md` already says so.
- **TRD §5.3**'s "Channels" row is marked [VERIFY@M0]; the plan records what the core and library were found to do
  and proposes the row's new words for the owner (the TRD is the owner's to change).
- **Shared pieces, owned elsewhere:** step 3a's top bar and renderer (read-only mode is new); step 3b's large title,
  toggle group, rows and nav bar (the dot is new); item 11's reaction pill (count-only use is new); item 12's viewer;
  item 15's link previews; item 17's `SetMuted` and mute words; item 15's shared name match; item 20's poll card (read-only
  results are new); item 21's `FetchAvatar`; item 22's `LeaveGroup` bridge. Whichever item is built first adds the
  shared bridge command; none of their documents is edited here.
- **Fork change order:** items 16, 20 and 21 have agreed fork changes to the same two core files (`src/backend.rs`,
  `src/backend/worker.rs`); items 22, 23 and 25 may add theirs. This item's fork pull request goes after the agreed
  ones; the plan names the order against what is merged then.
- **Core and library checked** at the fork's `android-core` f3e6f0b and whatsapp-rust 719f294: the list carries
  follower count, verification, invite code and role (`NewsletterMetadata`); `get_messages` pages by server number
  and returns views, reactions and votes; `subscribe_live_updates` pushes reactions and votes, not views; live posts
  carry `newsletter_server_id`; the library downloads media with no media key. The core stores no server number and
  no counts today; its `mark_read` would send receipts to a channel's ids.

## Questions for the owner

1. **Receipts.** Opening a channel on the phone adds to each post's view count. Should ZapFast do the same, or only
   sync the read mark so the phone shows the channel read? Recommendation: only the read mark; your views count
   once, from the phone, and the core has no tested path for channel receipts.
   **Answer (owner, 2026-12-23):** yes, only the read mark.
2. **Catching up after being offline.** If posts that arrived while ZapFast was offline do not reach it on
   reconnection, a row's preview and dot stay behind until you open that channel. Should the core then fetch the
   newest posts of each followed channel after each connection (one channel at a time, about 20 posts each)?
   Recommendation: yes, but only if the build finds missed posts do not arrive by themselves.
   **Answer (owner, 2026-12-23):** yes.
3. **View counts.** DESIGN's Channel draws the view count only on the photo post; WhatsApp shows it on every post.
   Show it on every post that has one? Recommendation: yes, as WhatsApp does.
   **Answer (owner, 2026-12-23):** yes.
4. **Channels you run.** If you are an admin or owner of a channel, "Only admins can post" reads oddly. Show "Post
   from WhatsApp on your phone" there instead? Recommendation: yes; posting stays on the phone.
   **Answer (owner, 2026-12-23):** yes.
5. **EGM review.** Run the EGM review on this spec before you accept it (installed for this session only)?
   Recommendation: run it; the spec adds a fork change and acts on the real account (mute, unfollow, read).
   **Answer (owner, 2026-12-23):** run it.

## Revisions

- 2026-12-23: drafted from the accepted intent.
- 2026-12-23: the owner's answers recorded (yes to each recommendation and to the EGM review; the owner answered
  a short summary of the questions in the chat).
