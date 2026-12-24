# Spec: the Updates tab and channel feeds

**Status:** Accepted (owner, 2026-12-24)
**Triage:** [TR-067](../../triage.md) · **Intent:** [intent.md](intent.md) · **Written:** 2026-12-23
**From:** [PRD §9.12](../../../PRD.md#912-updates-tab-upd) F-UPD-1, F-UPD-2, F-UPD-4, F-UPD-5;
[PRD §11.5](../../../PRD.md#115-updates), [§8](../../../PRD.md#8-information-architecture-and-navigation);
[TRD §5.3](../../../TRD.md#53-commandevent-coverage-ffi-surface) (the "Channels" row);
[PRD §7.3](../../../PRD.md#73-blocked-on-the-upstream-core-not-v1-tracked),
[§16](../../../PRD.md#16-future-and-out-of-scope);
[DESIGN](../../design/DESIGN.md) [§11](../../design/DESIGN.md#11-per-screen-specifications)
"Updates" and "Channel", §15 rows 43 and 44, `screens/Updates-*.png`, `screens/Channel-*.png` ·
[build order](../../README.md#build-order) item 24
**Modules:** [07 Updates](../../system-review/07-updates.md),
[03 Conversation and messaging](../../system-review/03-conversation-and-messaging.md),
[04 Media, voice and expressions](../../system-review/04-media-voice-and-expressions.md),
[10 Platform](../../system-review/10-platform.md)
**EGM review:** spec 2026-12-24: 0 blocker, 19 major, 31 nit; 41 fixed, 6 contested, 3 escalated, 0 declined

<!-- Status becomes: Accepted (owner, YYYY-MM-DD) | Superseded by change NNN.
     EGM review becomes the result line written by the egm-gate skill, or: skipped (role, YYYY-MM-DD): reason.
     It must be one of those two before the status is Accepted.
     Behaviour as a user or caller sees it. How to build it belongs in plan.md. -->

## Summary

The Updates tab lists the WhatsApp channels the owner follows, newest post first, with search, filters, a dot on
the nav bar for unread posts and an empty state that points to the phone. A tap opens a channel's read-only feed in
the conversation's renderer, with counts, older posts loaded from WhatsApp, a mute bell and a menu to share or
unfollow. One fork change gives the core what this needs.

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
  link (from its invite code) and the owner's role in it (follower, admin, or the channel's creator, which WhatsApp
  calls owner). **A channel you run** is one where that role is admin or creator.
- **A post's counts** are its view count and its reaction counts (each reaction's emoji with how many people
  reacted with it). Poll posts also have vote counts.
- **The feed** is a channel's screen (DESIGN Channel). **Updates** is the tab (DESIGN Updates).
- **A short count** is a number in the phone language's compact form, cut and never rounded up: "412", "1.2K",
  "12.4K" for 12,480, "124K", "2K" for 2,000, "1.2M" (in English). The plan uses Android's compact number format.
- **A post's server number** is WhatsApp's number for a post within its channel; pages are asked for by it.
- **A channel's read mark** is the newest post the owner has read. A post newer than it is unread, however it
  arrived (review point 4).
- **ZapFast desktop** is the core's own desktop app.
- **Intent question N** is a question in [the intent](intent.md#open-questions); **spec question N** is one in
  [this spec's questions](#questions-for-the-owner); **review point N** is one in [Review points](#review-points).
- **Numbering.** A build-order item is a row of [the build order](../../README.md#build-order); its documents are a
  numbered change under `docs/changes/`, with a triage row (TR-nnn). Items used here: item 9 the conversation (spec
  016), item 11 message actions, item 12 media viewer (spec 019), items 13 and 14 media send and voice notes, item 15
  share and links (spec 030), item 16 notifications (spec 031), item 17 chat-list actions (spec 032), item 18 search
  (spec 033), items 19 and 20 stickers and polls, item 21 contacts (spec 036), item 22 groups, item 23 privacy, item
  25 voice calls, item 31 P2 items. **Step 3a** and **step 3b** are
  [change 020](../020-expressive-overhaul/spec.md)'s conversation step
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
  20 are built; media downloads by the same automatic rule as in chats (intent question 11).
- Hands-on runs follow AC-24 (intent question 12).

## What will change

### Which channels are shown (F-UPD-1)

- Updates lists the followed channels. The core keeps whether each channel is followed from the server's latest
  list, so the answer holds after a restart and offline: a channel unfollowed on the phone leaves Updates at the next
  connection and stays gone, and one followed again comes back at the next connection (review point 3,
  spec question 7).
- The chat list keeps leaving channels out (spec 015, item 17); global search keeps leaving their posts out (item
  18). Nothing in Chats changes.
- An unfollowed channel's stored posts stay in the local database and are not shown, as the core does today
  (`finish_leave` keeps a left chat's history); following it again on the phone brings it back with them, and its
  new posts are stored again.

### Updates (F-UPD-1, F-UPD-5; DESIGN Updates)

- **Title row:** the large title "Updates" (step 3b's large title) with two trailing tonal icon buttons, Search
  (`search`) and More (`more_vert`).
- **Filters:** step 3b's connected toggle group, "All", "Unread", "Muted"; "All" on each start. Unread lists the
  channels with unread posts, muted or not. Muted lists muted channels.
- **Section header:** "Channels you follow", shown when at least one row is.
- **Rows** (one per channel, newest post first; a channel with no post goes last, A to Z by name):
  - the channel's picture in a rounded square (radius 18 dp), initials while loading or when it has none (item
    21's picture fetch, as specified there, covers channels);
  - the name, cut with "…" at one line, then the `verified` badge (filled, `primary`) when the channel is verified;
  - the time of the last post, by spec 015's rule ("09:12", "Yesterday", "Mon", a short date), in `primary` when
    the channel has unread posts;
  - the last post's preview, one line, by spec 015's preview rule ("📷 Photo", a caption, the text, "This message was
    deleted"); no sender name; empty when the channel has no post;
  - at the end of the second line, a dot (`primary`) when the channel has unread posts, else `notifications_off` when
    it is muted. A muted channel with unread posts shows the dot. No unread number.
- **A tap** on a row opens its feed. Long press does nothing in this item.
- **Live:** new posts, mute changes, details and pictures update the rows in place, keeping the scroll; the order
  follows the newest post.
- **Filter with nothing in it:** **"No unread updates"** (Unread) or **"No muted channels"** (Muted), in the list's
  place.

### Search (F-UPD-5)

- Search turns the title row into a search field, **"Search channels"**, with a back button; the filters stay and
  apply to the results.
- Matching is item 15's shared name match, as item 18 uses it: the name contains the search text, compared case- and
  accent-blind ("report" and "RÉPORT" find "Trail Report"). Posts' text is not searched (intent question 8).
- No match: **"No channels found"**. Back or the system back empties the field and leaves search.

### Updates' menu (intent question 7)

- **"Mute all channels"** shown when any followed channel is unmuted; mutes each unmuted one.
- **"Unmute all channels"** shown when any followed channel is muted; unmutes each muted one.
- Each needs a connection (item 17's rule for mute): not connected, it changes nothing and says **"Connect to
  WhatsApp to mute channels"** (or "unmute"). Connected, the rows' `notifications_off` icons change at once and
  **"Channels muted"** (or **"Channels unmuted"**) shows. The core reports each channel's result (review point 5): a
  channel the server refuses or that fails goes back to its old state, and **"Couldn't change 1 channel. Try
  again."** (or "{n} channels") shows once for that menu action.
- With no channel followed, the menu is not shown.

### Empty state (F-UPD-4, intent question 10)

- With no followed channel (after the server's list, or before it with none stored): the section header and filters
  are not shown; in their place a `campaign` icon and **"Follow channels from WhatsApp on your phone, and they show
  up here."** Search is not shown.

### The nav bar's dot (intent question 9)

- Step 3b's nav bar shows a dot (no number) on Updates while any followed, unmuted channel has unread posts.
  It goes when they are read or muted. Muted channels never light it. Channels never notify (spec 031).

### The feed (F-UPD-2; DESIGN Channel)

- **Top bar** (step 3a's conversation top bar): back; the channel's picture as a rounded square; the name and the
  `verified` badge; under it **"{short count} followers"** ("12.4K followers", "1 follower"), or nothing until the
  details are known; then the **bell** and **More**. The header itself is not tappable (no channel info screen).
- **Posts:** the renderer in read-only mode. Every post is an incoming bubble at 90% of the width, with no sender
  name. It shows:
  - the date pills, and the meta line's time and "edited";
  - link previews (item 15's previews);
  - photos and videos (a tap opens the viewer; they download by the same automatic rule as in chats), and documents;
  - "This message was deleted" for a post the channel removed;
  - the chats' labelled placeholders for voice notes, stickers and polls until items 14, 19 and 20; once item 20 is
    built, a poll shows its results and vote counts, not votable.
- **A post's time** is when it was first posted; an edit adds "edited" and does not move it.
- **View count:** before the time in the meta line, `visibility` and the short count ("8.1K"), on every post that
  has a view count (spec question 3). None when the count is not known. WhatsApp may send view counts only to a
  channel's admins, so a follower may never see one (review point 1, spec question 6).
- **Reaction pills:** item 11's pill under the bubble, one pill per post, listing up to three emojis with their short
  counts, most reacted first, joined by " · " ("👍 412 · ❤️ 96"). A post with no reactions has no pill. Pills are not
  tappable.
- **Not in the feed:** swipe to reply, selection, long-press actions and the composer. Item 11 decides later whether
  posts get Copy or Forward.
- **Bottom bar:** a read-only pill with `campaign` and **"Only admins can post"**, and beside it the **share
  button** (`share`, `secondaryContainer`). In a channel you run, the pill says **"Post from WhatsApp on your
  phone"** (spec question 4). With no link known, the share button is not shown.
- **Opening:** the feed opens at the first unread post with the unread divider (spec 016), or at the newest post.
  The core then fetches the channel's newest page from WhatsApp, which adds missed posts and refreshes the counts;
  the scroll position is kept while the page is added.
- **Nothing stored yet:** connected, a progress indicator in the middle until the first page is added; if it fails,
  **"Couldn't load this channel's posts"** with **"Try again"**; a channel with no posts shows **"No posts yet"**.
  Not connected, **"Connect to WhatsApp to see this channel's posts"** in the middle.
- **No post twice, no gap:** a fetched post that is already stored is matched to it, never shown twice; when the
  newest page does not reach the stored posts, the feed keeps fetching older pages until it does, so no posts are
  missing between them (review point 7).
- **Live:** new posts arrive at the bottom as in a chat (spec 016's rule for the scroll position and the "new
  messages" button). While the feed is on screen, reaction counts (and poll votes) change as WhatsApp reports them.
  View counts change when a page is fetched again (WhatsApp does not push them).

### Older posts (F-UPD-2; intent question 1)

- Scrolling to within a screen of the oldest shown post asks the core for the next older page from WhatsApp.
  A progress indicator shows at the top while it loads; the posts are added above with the position kept.
- When WhatsApp has no older post, nothing more is asked in that visit and the top shows the oldest post with its
  date pill.
- **Failure:** **"Couldn't load older posts"** with a **"Try again"** button at the top. **Not connected:** what
  the local database holds is shown; at the top, **"Connect to WhatsApp to load older posts"**. The feed asks again
  once connected, if it is still at the top.
- Fetched posts are kept in the local database like live ones, so they show offline next time. Unread follows the
  read mark (see "Words used here"): older pages are never unread; never a fetched post notifies.
- How far back WhatsApp answers is the server's choice; the build records what it saw (AC-24).

### Read state (intent question 9; spec question 1)

- Opening the feed moves the read mark to the newest post in the local database, at once, and syncs it to the
  phone through the same account-wide read state the core uses for chats. Posts arriving while the feed is on screen
  are read at once. Not connected, the mark shows here at once and reaches the phone on the next connection (item
  17's rule for mark read).
- ZapFast sends no per-post receipts to the channel, so it does not add to a post's view count (spec question 1).
- **Assumption** (review point 8): the phone honours that read state for a channel. If the hands-on run (AC-24)
  finds it does not, the channel is read here only, and the owner is asked before the words "and on the phone"
  change anywhere.
- A read made on the phone shows here when the core next receives the account's read state.

### Mute (intent question 4)

- The bell shows `notifications` (not muted) or `notifications_off` (muted). A tap mutes or unmutes at once, on
  WhatsApp's server and in the account's chat settings, which the phone shares (the core's `SetMuted` does both
  for a channel), with the snackbar **"Channel muted"** or **"Channel unmuted"**.
- Not connected: nothing changes and **"Connect to WhatsApp to mute this channel"** (or "unmute") shows. Refused or
  failed (the core reports the result, review point 5): the bell goes back and **"Couldn't change this channel. Try
  again."** shows. If only one of the two changes succeeded, the core puts it back, so the server and the phone
  agree.
- A mute made on the phone shows here at the next list or mute update.

### The feed's menu (intent questions 5, 6, 7)

- **"Share channel link":** opens Android's share sheet with the link `https://whatsapp.com/channel/{invite code}`
  and the channel's name as the subject. Not shown with no link known. The share button does the same.
- **"Unfollow"** (not shown in a channel the owner created, which WhatsApp does not let its creator leave): a
  dialog, title **"Unfollow {name}?"**, text **"You'll stop getting its updates on all your
  devices. You can follow it again from WhatsApp on your phone."**, buttons **"Cancel"** and **"Unfollow"**.
  - Unfollow needs a connection: not connected, the dialog is not opened and **"Connect to WhatsApp to unfollow"**
    shows.
  - On Unfollow: a progress indicator in the dialog's button until the core reports the result (it always answers;
    the request has its own time limit). When the server agrees, the feed closes, Updates shows without the
    channel, and **"Unfollowed {name}"** shows. Refused or failed: the dialog closes, the feed stays and
    **"Couldn't unfollow. Try again."** shows. A retry on a channel already left counts as success (review point
    6).
  - Unfollowing is real on the account: the phone stops following too.

### Accessibility (DESIGN §13)

- A row reads: name, "verified" when it is, "unread updates" when it has unread posts, "muted" when it is muted
  (both when both), the preview, the time. Its click label is
  "Open channel".
- The bell reads "Mute channel" or "Unmute channel"; the share button "Share channel link"; More "More options".
- A view count reads "{n} views" with the full number ("8,124 views"); a pill reads each reaction in full ("412
  reactions 👍, 96 reactions ❤️"); the follower line reads the full number when known.
- The nav bar's Updates item reads "Updates, new updates" while the dot shows.
- Search's field, the filters and the dialog use step 3b's search field and toggle group and item 17's dialog,
  with their labels. Touch targets are at least 48 dp.

### Bridge (module 10)

What a caller sees; the plan says how.

- A channel event, separate from the chat event, passes followed channels to Updates, so channel data never
  reaches the chat list. Each channel has its name, whether its picture is loaded, mute, unread count, last post,
  and its details once known.
- Channel posts cross the bridge to the feed like a chat's messages (the bridge's filter that keeps them out of
  chats stays), each with its counts once known.
- Commands: mute and unmute a channel (the bridge command item 17 specifies for `SetMuted`, with no time); mark
  read (spec 016's); unfollow (the core's `LeaveGroup`, which item 22 also uses for groups); fetch a channel's
  newest or older page; watch and stop watching a channel's counts; fetch a channel's picture (item 21's
  `FetchAvatar`).
- Events: a page's result (posts added, no older posts, failed, not connected); a post's counts changed; a channel's
  details; a mute's result per channel; the unfollow result.
- The fake core does each of these, including no older posts, a gap, failure, not connected, a refused mute, an
  unfollow refused, a channel you run, a channel with no link, and counts in the millions.

### The fork change (intent questions 1, 2, 6; spec questions 1 and 2)

One fork pull request, one move of the core's pointer. What it adds, as a caller sees it:

- **Details:** the core keeps each followed channel's follower count, verification, invite code and the owner's role
  from the list it already asks for at each connect, and passes them in an event.
- **Followed:** from each list, the core keeps whether each channel is followed, and clears it for one the list
  leaves out; a channel the list names again loses its left mark, so its new posts are stored (review point 3,
  spec question 7).
- **Pages:** a command to fetch a channel's newest page, or the page older than a post; the core stores the posts it
  did not have, matched to stored ones so none is stored twice, with each post's server number, first-posted time and
  counts, and answers with the result. Edited and removed posts in a page update the stored ones.
- **Counts:** the core keeps each post's view, reaction and vote counts, updates them from each page, and while a
  feed is watched asks WhatsApp to push count changes, renewing the request until the feed stops watching. Live posts
  keep their server number, so their counts can be matched.
- **Read:** a channel's read is its own path: it syncs the read mark and sends no per-post receipts (spec question
  1). The chats' `mark_read` is unchanged.
- **Results:** a channel's mute and unfollow report success or failure to the caller (review point 5); a mute that
  half succeeds puts the other half back.
- **Catching up** (spec question 2) needs no fork code of its own: after each connection, the app asks for the newest
  page of each followed channel, one channel at a time, through the page command above. The app does this only if
  the build finds that posts missed while ZapFast was offline do not arrive by themselves (review point 2), so the
  fork pull request is the same either way. Posts it adds that are newer than a channel's read mark are unread and
  light the nav bar's dot.
- **Media:** the build checks that the core's download handles a channel's media, which WhatsApp does not encrypt
  end to end; the library supports it. If the core's download does not, the fix goes in the same pull request.
- **ZapFast desktop:** its behaviour stays as it is. The new commands and the channel read path are ones it does
  not send, and the new stored fields (followed, details, server numbers, counts) are ones it does not read. The
  mute result is new for it too: its channel mute puts back a half that failed (review point 9,
  spec question 8).

## What will not change

- **Chats:** the chat list, its filters and global search keep leaving channels out (items 9, 17, 18).
- **Notifications:** channels never notify (spec 031).
- **The renderer in chats** (step 3a): read-only mode is a setting of the feed; chats behave as before.
- **Following a channel, finding channels, Status, posting, reacting and voting:** not offered (PRD §7.3, §16;
  intent question 3). Channel links in messages open the browser, as today (spec 030).
- **Channel info:** no screen; the header is not tappable.
- **Forwarding or copying a post:** item 11's later choice.
- **The voice mini player** above the nav bar on Updates (DESIGN Updates): item 14's; Updates' list keeps
  bottom space for it.
- **Permissions:** none added. **Settings:** none added.

## Rules and edge cases

- **Order:** newest post first by its time; equal times by channel id. A channel whose only post was removed keeps
  that post's time.
- **Names:** a channel with no name yet shows "Channel" (initials "C") until the server's list names it; the core
  already fills names from the list.
- **Long names** are cut with "…" in rows and in the top bar; the badge stays visible.
- **Counts unknown** (before the first page or list): no follower line, no view count, no pills; never "0
  followers".
- **0 followers:** the library writes 0 when the server sends no count; the line is not shown.
- **A post with more than three emojis** shows the three most used; equal counts keep the server's order.
- **A removed post's counts** are not shown.
- **A channel the owner runs:** the same read-only feed; the pill words change (spec question 4). Posting stays on
  the phone.
- **A suspended or deleted channel** (the server's state is not active): the row stays while the server lists it;
  the feed shows what is stored and no older posts.
- **Two devices:** a mute made on the phone shows here at the next list or mute update, a read when the core next
  receives the account's read state; one made here shows on the phone.
- **Unlink:** the channels, posts, counts and details go with the account's data, as today.
- **Rotation and process death:** the filter, search text and the feed's scroll position are kept.
- **Logs** never contain a channel's id, name, link, invite code, post text or counts (PRD F-SEC-8).

## Alternatives considered

- **Show channels in the chat list** under a Channels filter, as ZapFast desktop does: PRD §8 and §11.5 put them on
  Updates, and items 9 and 17 already leave them out of Chats.
- **No fork change:** the feed would hold only posts that arrived live, with no counts, badge or link (intent
  question 1).
- **Fetch counts for every channel at connect:** many requests on each connect for numbers seen only in a feed;
  counts are fetched when a feed opens instead. Catching up differs: it runs only if missed posts do not arrive by
  themselves, and fixes what a row shows.
- **Keep "followed" only for one run of ZapFast:** an unfollowed channel would come back after every restart until
  the next list (review point 3).
- **Send view receipts** as the phone does: the core has no tested path for channel receipts (spec question 1).
- **A channel info screen** with description and follower list: not in DESIGN; the top bar and menu cover the
  intent's needs (intent question 7).
- **Search posts' text:** posts can be many and are not the owner's messages; item 18 leaves them out too (intent
  question 8).

## Risks and limits

- **Unfollow is real** on the account and cannot be undone from ZapFast; following again is on the phone.
  Mitigated by the dialog, and by hands-on runs only on a channel the owner names, followed again on the phone after
  (AC-24).
- **Mute is real** on the server and the phone; hands-on runs put it back.
- **A read is real:** opening a feed moves the channel's read mark on the phone too. Hands-on runs read only
  channels the owner already follows.
- **WhatsApp's rate limits:** each feed opening fetches one page, each scroll up one more, and a gap a few more;
  catching up, if built, asks once per followed channel after each connection; "Mute all" asks twice per channel.
  The count watch renews only while a feed is on screen. A refused request shows as a failure with "Try again". The
  plan sets the page size, the pace of catching up and of "Mute all", and the renewal.
- **How far back:** WhatsApp decides how many old posts it returns; the build records it.
- **Posts missed while offline:** whether WhatsApp delivers them on reconnection is not known; the plan probes it
  before the fork pull request, and the build records it (spec question 2). Without catching up, a row's preview
  stays behind until its feed is opened.
- **View counts** may reach only a channel's admins; the library's notes say a follower's capture never carried one
  (review point 1).
- **Counts go stale:** view counts change only when a page is fetched; a closed feed shows the last known numbers.
- **Channel media** downloads without end-to-end encryption, by WhatsApp's design. Whether the core checks the
  file's hash for it is not yet checked; the plan does.

## Acceptance criteria

| ID | When | Then | Checked by |
|---|---|---|---|
| AC-1 | Updates with 0, 1 and 40 followed channels; a channel left on the phone, then a connection, then a restart offline; one followed again; equal times; a channel with no name | Rows newest post first, ties by channel id, channels with no post last A to Z; the empty state at 0, with no menu and no search; the left one gone after the connection and still gone after the restart; the re-followed one back with its posts; "Channel" with "C" | View model test on the fake core; Rust test in the fork; screenshot tests light and dark |
| AC-2 | Rows: verified; not verified; unread muted; unread unmuted; read muted; read; a removed last post; a photo post; no post; a 120-character name in the row and the top bar | Badge; no badge; dot; dot; `notifications_off`; nothing; previews by spec 015's rule, time in `primary` when unread; name cut, badge kept in both | Screenshot tests light and dark; unit test |
| AC-3 | Filters All, Unread, Muted, each with matches and with none; with search text | The listed channels; "No unread updates", "No muted channels"; filters apply to results | View model test |
| AC-4 | Search "report", "TRAIL", an accented name, a word inside a post, no match; back | Names containing the text, case- and accent-blind; posts not searched; "No channels found"; field emptied and search left | View model test |
| AC-5 | Updates' menu with all muted, none, mixed; each item connected, not connected, one channel refused | Only the items that apply; all change at once with "Channels muted" or "Channels unmuted"; connection words; the refused one goes back and "Couldn't change 1 channel. Try again." once | View model test on the fake core |
| AC-6 | The nav dot: an unmuted channel gets a post; it is read; a muted one gets a post; a mute while unread; catching up adds posts newer than the read mark | Dot on; off; no dot; off; on | View model test; screenshot tests light and dark |
| AC-7 | Open a feed: with unread posts; with none; nothing stored and connected (loading, failed, no posts); nothing stored and not connected; the newest page not reaching the stored posts; a page overlapping stored posts | The unread divider; the newest post; progress, then "Couldn't load this channel's posts" with "Try again", or "No posts yet"; "Connect to WhatsApp to see this channel's posts"; older pages fetched until they meet, no gap; no post twice | View model test on the fake core; Rust test in the fork |
| AC-8 | The top bar with 12,480 followers; details unknown; 1 follower; 0 from the server; 1,250,000; verified; the header tapped. The short count of 999, 1,000, 2,000, 99,999, 100,000, 999,999 | "12.4K followers"; nothing; "1 follower"; nothing; "1.2M followers"; badge; no action. "999", "1K", "2K", "99.9K", "100K", "999K" | Unit test of the short count; screenshot tests light and dark |
| AC-9 | Posts: text, photo, video, document, link preview, edited (an old post edited today), removed, voice note, sticker, poll | Renderer bubbles at 90% width, no sender names; viewer for photo and video; placeholders for the last three until their items; "edited" at its first-posted time and date pill, the row's order unchanged; the removed line | Screenshot tests light and dark; UI test |
| AC-10 | View counts: known on a text and a media post, unknown | `visibility` and the short count before the time on both; none | Screenshot tests light and dark |
| AC-11 | Reaction pills: none, one emoji, five emojis with ties; a removed post with counts | No pill; "👍 412"; three most used, ties in the server's order; no pill | Unit test; screenshot tests light and dark |
| AC-12 | Swipe, long press, tap a pill, tap a poll option | Nothing happens | UI test |
| AC-13 | Scroll up: older page arrives; no older; failure then Try again; not connected then connected | Posts above, position kept; no more requests that visit; "Couldn't load older posts" then the page; the connect line, then the page once connected | View model test on the fake core |
| AC-14 | Fetched pages: an older page; a newest page with posts newer than the read mark | Stored; shown offline next time; the older page unread-free; the newer posts unread; no notification | Repository test on the fake core; Rust test in the fork |
| AC-15 | Live: a new post while the feed is open, scrolled to the bottom and scrolled up; reaction counts change; the feed leaves the screen; Updates' rows change in a burst | Spec 016's scroll rules; counts change in place; the watch is no longer renewed; rows update in place, scroll kept | View model test on the fake core; Rust test in the fork |
| AC-16 | Read: open a feed connected and not connected; a post arrives while open | Read here at once; the read mark reaches the phone, on connection when offline; no per-post receipt sent | Repository test; Rust test in the fork |
| AC-17 | The bell connected, not connected, refused; the channel call refused and the account's mute agreed | Icon changes at once with "Channel muted" or "Channel unmuted"; connection words, nothing changes; goes back with the failure words; the core puts the agreed half back and the bell goes back | View model test on the fake core; Rust test in the fork |
| AC-18 | Share with a link, without one | Share sheet with the link and name; button and menu item not shown | UI test |
| AC-19 | Unfollow: Cancel; agreed; refused or failed; a retry on a channel already left; not connected; a channel the owner created | Nothing; progress in the button, then the feed closes, row gone, "Unfollowed {name}"; the feed stays with "Couldn't unfollow. Try again."; as agreed; connection words, no dialog; no Unfollow item | View model test on the fake core |
| AC-20 | A channel you run; a suspended channel | "Post from WhatsApp on your phone"; stored posts, no older ones | Screenshot tests light and dark; view model test |
| AC-21 | The bridge on sample data | Followed channels reach Updates and never the chat list; posts reach the feed and never a chat; every new command reaches the core; each event maps; `Debug` printing shows no id, name, link, invite code, text or count | Rust unit tests in `zapfast-ffi` |
| AC-22 | The fork change | Details and followed kept from the list; pages stored with server numbers, first-posted times and counts, matched to stored posts, edits and removals applied; the watch renews and stops; live posts keep their server number; the channel read sends no receipts; mute and unfollow report results, a half-done mute put back; channel media downloads; chats' `mark_read` and desktop behaviour otherwise unchanged | Rust tests in the fork; the core's own test suite in CI |
| AC-23 | Rotation and process death on Updates with a filter and search text, and in a feed scrolled up; TalkBack on rows, the bell, the share button, More, pills, counts, the follower line and the nav bar's Updates item | All kept; each reads its words under Accessibility | UI test; TalkBack check on the phone |
| AC-24 | Hands-on on the owner's phone (intent question 12) | Read any followed channel: rows, feed, older posts to the end (how far back recorded), counts (whether any view count arrived, and in which role, recorded), live reactions, media in the viewer; whether the read mark shows on the phone, recorded; mute and unmute one channel the owner names, put back; unfollow one channel the owner names, followed again on the phone after, and its new posts stored; no channel name or post in kept screenshots | The owner's session, recorded in `build.md` |
| AC-25 | Logs during each action | No id, name, link, invite code, post text or count | Unit tests of `toString`s; logcat on the phone |

## Concerns

- **DESIGN Updates** draws the voice mini player above the nav bar: item 14 owns it. It shows no search field, empty
  state or menu entries; this spec adds them from PRD F-UPD-4, F-UPD-5 and intent question 7. **DESIGN Channel**
  draws a view count only on the media post; this spec shows it on every post that has one (spec question 3).
  DESIGN is the owner's: the plan proposes new words for DESIGN §11's two lines, and the owner decides.
- **PRD F-UPD-4** moves from item 31 to this item (owner, 2026-12-23); `docs/README.md` already says so.
- **TRD §5.3**'s "Channels" row is marked [VERIFY@M0]; the plan records what the core and library were found to do
  and proposes the row's new words for the owner (the TRD is the owner's to change).
- **Shared pieces, owned elsewhere:** step 3a's top bar and renderer (read-only mode is new); step 3b's large title,
  toggle group, rows and nav bar (the dot is new); item 11's reaction pill (count-only use is new); item 12's viewer;
  item 15's link previews and shared name match; item 17's `SetMuted` and mute words; item 20's poll card
  (read-only results are new); item 21's `FetchAvatar`; the `LeaveGroup` bridge command, which item 22 also uses.
  Whichever item is built first adds the shared bridge command and its result; none of their documents is edited here.
- **Fork change order:** items 16, 20 and 21 have agreed fork changes to the same two core files (`src/backend.rs`,
  `src/backend/worker.rs`); items 22, 23 and 25 may add theirs. This item's fork pull request goes after the agreed
  ones; the plan names the order against what is merged then.
- **Core and library checked** at the fork's `android-core` f3e6f0b and whatsapp-rust 719f294: the list carries
  follower count, verification, invite code and role (`NewsletterMetadata`); `get_messages` pages backwards by
  server number and returns reactions and votes, and a view count only where the server sends one (its notes say a
  follower's capture never carried one); a post's `message_id` may be missing, and it has a first-posted time apart
  from the time an edit moves; `subscribe_live_updates` pushes reactions and votes, not views, and runs out on its
  own; live posts carry `newsletter_server_id`; the library downloads media with no media key. The core's
  `SetMuted` mutes a channel on the server and in the account's chat settings, and only logs a failure of the first;
  `leave_group` unfollows a channel and reports a failure only as an error message; `finish_leave` marks a left
  channel so a later list cannot undo it; `drop_unfollowed_empty_channels` removes only empty unlisted channels. The
  core stores no server number and no counts today; its `mark_read` would send receipts to a channel's ids.

## Review points

What the EGM review (2026-12-24) changed; the full reports stay outside the repository. Points 1, 3 and 9 were
put to the owner (spec questions 6, 7 and 8) and agreed; the rest are fixed above.

1. **View counts:** the library's notes say a follower's history never carried a view count, so spec question 3's
   premise ("WhatsApp shows it on every post") may not hold for most channels. The rule stays "shown when known".
2. **Catching up** is an app-side use of the page command, so the one fork pull request does not depend on what the
   build finds.
3. **Followed** is kept by the core from each list, so it holds after a restart, and a re-followed channel stores
   its new posts again (today's left mark would block them).
4. **Unread** follows the read mark, not where a post came from, so catching up can light the dot.
5. **Mute and unfollow** report their results; today the core only logs a failed channel mute, and reports a failed
   unfollow only as an error message.
6. **Unfollow** waits for the core's answer with no timer of its own; a retry on a channel already left counts as
   success; a channel's creator gets no Unfollow.
7. **Pages** never show a post twice and leave no gap between the newest page and the stored posts.
8. **The read mark on the phone** is an assumption the hands-on run checks.
9. **ZapFast desktop** would get the mute put-back too; the channel read path is separate, so desktop's read is
   unchanged.

Also fixed: the slices were removed (read state needed the fork change); a post's time is its first-posted time;
the feed's first-open states; a read is real (Risks); the rate-limit risk counts catching up and "Mute all"; the
short count uses the platform's compact form; DESIGN's two lines are the owner's to change; claims about the core
named in "Concerns"; AC rows for rules that had none; links, words and wording. Left to the plan (contested): the
pace of "Mute all" and catching up, a separate core file for channel code, when counts are written, and whether
late count pushes after a feed closes matter.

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

From the EGM review (2026-12-24):

6. **View counts for followers** (review point 1). WhatsApp may send a post's view count only to a channel's admins,
   so you may never see one in channels you only follow. Keep "show it on every post that has one", knowing it may
   show only in channels you run? Recommendation: keep it; it costs little, shows nothing when unknown, and the
   hands-on run records what arrives.
   **Answer (owner, 2026-12-24):** yes.
7. **Unfollowed on the phone, then a restart** (review point 3). Today's draft would show a channel you unfollowed
   on the phone again after each restart, until the next connection; and one you follow again would not store new
   posts. Should the core remember "followed" from each list instead? Recommendation: yes; a fork change of a few
   lines in the same pull request.
   **Answer (owner, 2026-12-24):** yes.
8. **ZapFast desktop's channel mute** (review point 9). Making a half-failed mute put itself back changes desktop's
   channel mute too (today it can end up muted on one side only). Accept that for desktop? Recommendation: yes;
   it only fixes a mismatch, and desktop's other behaviour stays.
   **Answer (owner, 2026-12-24):** yes.

## Revisions

- 2026-12-23: drafted from the accepted intent.
- 2026-12-23: the owner's answers recorded (yes to each recommendation and to the EGM review; the owner answered
  a short summary of the questions in the chat).
- 2026-12-24: the EGM review's points applied (see "Review points"); questions 6 to 8 added.
- 2026-12-24: the owner's answers to questions 6 to 8 recorded (yes to each, answered with items 22, 23 and 25's
  questions in the chat).
- 2026-12-24: accepted by the owner.
