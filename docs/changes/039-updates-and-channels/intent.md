# Intent: the Updates tab and channel feeds

**Status:** Accepted (owner, 2026-12-23)
**Triage:** [TR-067](../../triage.md) · **Raised by:** Owner · **Written:** 2026-12-23 by Claude, with the owner
**From:** [PRD §9.12](../../../PRD.md#912-updates-tab-upd) F-UPD-1, F-UPD-2, F-UPD-5 (and F-UPD-4, question 10);
[PRD §11.5](../../../PRD.md#115-updates), [§8](../../../PRD.md#8-information-architecture-and-navigation),
[§7.3](../../../PRD.md#73-blocked-on-the-upstream-core-not-v1-tracked), [§16](../../../PRD.md#16-future-and-out-of-scope);
TRD §5.3 (the "Channels" row, marked **[VERIFY@M0]**); DESIGN §11 "Updates" and "Channel", `screens/Updates-*.png`,
`screens/Channel-*.png`
**Build order:** 24

<!-- Status becomes: Accepted (owner, YYYY-MM-DD) | Rejected (owner, date): reason | Superseded by change NNN.
     Why and for whom. No solution design, no file names. -->

## Problem

The Updates tab is a placeholder: it shows its name and an icon and nothing else
(`android/app/src/main/kotlin/com/xenostar/zapfast/shell/MainShell.kt:189-195`). The WhatsApp channels the owner
follows are nowhere in ZapFast, because the chat list leaves them out on purpose (the bridge's `listed` filter,
`rust/zapfast-ffi/src/chats.rs:16`) and their posts never cross the bridge (`shown`,
`rust/zapfast-ffi/src/map.rs:539-543`). To read a channel the owner has to pick up the primary phone.

What the core does today (the fork at the submodule's commit f3e6f0b):

- **The list of followed channels.** At each connect it asks WhatsApp's server for the followed channels and keeps
  each one's name, picture and mute (`core/zapfast/src/backend/worker.rs:4450`, through the internal
  `ChannelNames`, `ChannelMutes` and `ChannelPictures`, `core/zapfast/src/backend.rs:1211-1221`). Channels are chats
  in its archive; it drops empty ones the server no longer lists (`worker.rs:4040`).
- **Posts.** A post that arrives while connected, or that history sync carries, is stored like any message. The core
  has no way to fetch a channel's older posts, so a feed holds only what happened to reach it.
- **Mute.** `SetMuted` on a channel mutes it on the server and in the phone's settings at once
  (`backend.rs:527`, `worker.rs:9224-9236`).
- **Leave.** `LeaveGroup` on a channel unfollows it through WhatsApp's channel API (`backend.rs:988`,
  `worker.rs:9806-9830`).
- **Picture.** `FetchAvatar` on a channel fetches its picture from the channel's own metadata
  (`backend.rs:366`, `worker.rs:11327`).
- **Not kept:** follower counts, the verified badge, view counts, reaction counts on posts, and the channel's link.
  The WhatsApp library the core uses has all of these: a channel's metadata carries its follower count, verification
  and invite code; fetching a channel's posts returns each post's view and reaction counts; and while a feed is open
  the server can push changed reaction counts (whatsapp-rust at the core's pinned revision 719f294,
  `src/features/newsletter.rs`: `NewsletterMetadata`, `get_messages`, `subscribe_live_updates`). The core calls none
  of them but the list.

The PRD's words:

> **F-UPD-1** (P1): List followed channels with avatar, name, last update preview, time and mute state.
>
> **F-UPD-2** (P1): Channel feed: read-only conversation-style feed, media, link previews and reaction counts where
> available; mute/unmute (core channel mutes).
>
> **F-UPD-4** (P2): Empty state explains that channel following is managed from the phone.
>
> **F-UPD-5** (P1): Updates has a search and filters: All, Unread, Muted.
>
> **§11.5:** Large title "Updates", then a "Channels" list with avatars, last update and an unread dot. The channel
> feed reuses the conversation renderer in read-only mode.

F-UPD-4 belongs to build-order item 31 (P2 items); question 10 asks whether to bring it here. Status stays out of v1
(PRD §7.3, §16): the core cannot read or post Status.

## Proposed outcome

- **Updates tab.** The large "Updates" title with search, then the All, Unread and Muted filters, then "Channels you
  follow": one row per followed channel with its picture, name, verified badge, the last post's preview and time,
  an unread dot, and a muted icon. Newest post first.
- **Search.** Finds followed channels by name (question 8).
- **Channel feed.** A tap opens the channel: a top bar with its picture, name, verified badge and follower count, a
  bell to mute or unmute, and a menu; below it the posts, drawn by the conversation's own renderer, read-only, with
  date pills, photos and videos (opening the viewer), link previews, view counts and reaction counts. At the bottom,
  "Only admins can post" and a share button. Scrolling up loads older posts from WhatsApp (question 1).
- **Read state.** Opening a channel marks it read, here and on the phone. The Updates item in the nav bar shows a
  dot while an unmuted channel has unread posts (question 9).
- **Mute.** The bell, and the Muted filter, show and change a channel's mute, on the phone and WhatsApp's server too.

The owner would notice it the first time they catch up on a channel in ZapFast instead of on the phone.

## Affected users and systems

- **Users:** the owner, on the OnePlus Nord CE 4 and the Moto, reading the channels they follow.
- **Modules:** [07 Updates](../../system-review/07-updates.md) (the tab and the feed), [03 Conversation and
  messaging](../../system-review/03-conversation-and-messaging.md) (the renderer in read-only mode), [04
  Media](../../system-review/04-media-voice-and-expressions.md) (photos and videos in posts open the viewer),
  [10 Platform](../../system-review/10-platform.md) (the bridge's new commands and events, the fork change, the nav
  bar's dot).
- **Outside systems:** WhatsApp's servers and the owner's phone. Opening a channel marks it read on the phone; mute
  changes the channel on the server and in the phone's settings; unfollowing (question 5) removes it from the
  account everywhere. Fetching older posts and counts asks WhatsApp's server; nothing is posted.

## Constraints

- **Documents now, build later** (owner, 2026-12-22): only the intent, spec and plan are written now. The plan's
  part 1 (bridge, data and core work, no screens) follows the spec; part 2 (the screens) waits for the overhaul
  steps it uses: step 3a (the conversation, TR-052, change 025: the feed reuses its renderer, bubbles and top bar)
  and step 3b (the chat list and tabs, TR-053, change 026, plan in PR 91: the large title, the filter button group,
  the rows and the nav bar). It is built in the owner's own Claude Code session, after the overhaul.
- **Work it meets** (checked 2026-12-23 on `main` and the open pull requests):
  - **Item 17** (TR-059, plan part 1 agreed) brings `SetMuted` across the bridge for chats; the channel bell reuses
    it. Its chat list keeps leaving channels out, and this item does not change that.
  - **Item 16** (TR-058, plan part 1 agreed) decided that WhatsApp channels never notify. This item keeps that, so a
    new post shows only as the unread dot.
  - **Item 18** (TR-060, plan part 1 agreed) leaves channel posts out of the global search. The Updates search is
    this item's own and searches channel names only (question 8).
  - **Item 21** (TR-063, plan part 1 agreed) brings `FetchAvatar` and pictures across the bridge; channel pictures
    come through the same command. Whichever is built first adds it.
  - **Item 22** (groups, written in parallel) brings `LeaveGroup` across the bridge for groups; Unfollow
    (question 5) uses the same core command. Whichever is built first adds it.
  - **Item 12** (merged): the viewer and downloads. Channel media are not end-to-end encrypted and download by a
    different path; the spec checks that the core's download handles them.
  - **Items 13, 14, 19 and 20**: a post's voice note, sticker or poll draws once that item is built (question 11).
    Item 14 also owns the voice mini player that DESIGN draws above the nav bar on Updates; this item only leaves it
    room.
  - **Item 11** (TR-049, open PRs 69 and 74): owns reactions in chats. Channel reaction pills show counts only and
    reuse its pill's looks (question 3).
  - **Item 15** (TR-057): opens `wa.me` and group invite links. Channel links are not among them (question 5).
  - **Item 23** (written in parallel): the app lock covers the whole app, Updates included; nothing else in common.
  - **Item 25** (written in parallel): nothing in common. **Item 31** holds F-UPD-4 (question 10).
- **Fork change, and its order.** Questions 1, 2 and 6 need one fork change: fetch older posts, keep the counts,
  the badge and the link, and pass live count changes while a feed is open. It goes in one fork pull request, and the
  core's pointer moves once (CLAUDE.md "Bundle core changes"). Items 16, 20 and 21 already have agreed fork changes
  to the same two core files (`backend.rs`, `backend/worker.rs`), and items 22, 23 and 25 may add their own: this
  item's fork change goes after those already agreed, and the plan names the exact order.
- **The real account.** Opening a channel marks it read on the phone; mute and unfollow are real. Hands-on runs use
  only what the owner names for that run (CLAUDE.md "Safety", question 12). CI and screenshot tests use
  `FakeCoreBridge` and DESIGN §12 sample data only (the mocks' "Trail Report", "City Weather" and so on).
- **No new permission.** Sharing a channel's link uses Android's share sheet.
- **What must not change:** the chat list leaves channels out; the conversation renderer's behaviour in chats; the
  desktop build's behaviour (any fork change keeps today's meaning for the desktop app).
- Channel names, posts and pictures never go into logs, fixtures, screenshots or commits (PRD F-SEC-8).

## Open questions

For the owner, in one message. Each has a recommendation.

1. **Older posts.** The core keeps only posts that reached it live or by history sync, so a feed can start
   mid-story or be nearly empty. Add a fork change that fetches a channel's posts from WhatsApp when the feed opens,
   and older ones when the owner scrolls up?
   Recommendation: yes, as this item's fork change; the spec checks how far back WhatsApp answers.
   **Answer (owner, 2026-12-23):** yes.
2. **Counts and the badge.** DESIGN shows follower counts, the verified badge, view counts on posts and reaction
   counts under them. The core keeps none of these. Keep them in the same fork change, and update reaction counts
   live while a feed is open? Recommendation: yes; counts shortened as WhatsApp does ("12.4K followers", "8.1K").
   **Answer (owner, 2026-12-23):** yes.
3. **Reacting and voting.** The PRD makes the feed read-only. WhatsApp lets followers react to a post and vote in a
   channel's poll, and the library could send both, but the core does not. Keep this item read-only: reaction pills
   and poll results shown, not tappable? Recommendation: yes, read-only; reacting and voting can be a later item.
   **Answer (owner, 2026-12-23):** yes.
4. **Mute.** A channel's mute is on or off, with no duration. The bell turns it on or off, on the phone and
   WhatsApp's server too, and the row shows the muted icon. Recommendation: yes, on and off only.
   **Answer (owner, 2026-12-23):** yes.
5. **Following and unfollowing.** The core can unfollow a channel, but not find or follow one. Offer Unfollow in a
   channel's menu, with a confirmation, and leave following to the phone (a channel link in a message opens the
   browser, as today)? Recommendation: yes.
   **Answer (owner, 2026-12-23):** yes.
6. **The share button.** Share the channel's link (`https://whatsapp.com/channel/…`) through Android's share sheet,
   from the channel's invite code (part of question 2's fork change)? Forwarding one post into a chat is item 11's
   forward, later. Recommendation: yes.
   **Answer (owner, 2026-12-23):** yes.
7. **The two menus.** DESIGN shows a menu on Updates and on the channel but lists no entries. Updates: "Mute all
   channels" and "Unmute all channels", as ZapFast desktop has. Channel: Share channel link and Unfollow (the bell
   already mutes). No channel info screen. Recommendation: yes.
   **Answer (owner, 2026-12-23):** yes.
8. **Search.** Search channel names only, not the text of posts? Recommendation: names only; the global search
   (item 18) leaves channel posts out too.
   **Answer (owner, 2026-12-23):** yes.
9. **Read state and the tab's dot.** Opening a channel marks it read here and on the phone; the Updates item in the
   nav bar shows a dot while an unmuted channel has unread posts, as WhatsApp does; channels never notify (item 16).
   Recommendation: yes.
   **Answer (owner, 2026-12-23):** yes.
10. **Empty state (F-UPD-4, P2, item 31).** When no channel is followed, show one line saying channels are followed
    from WhatsApp on the phone, so the tab is never blank? It is small enough to bring into this item.
    Recommendation: yes, move F-UPD-4 here.
    **Answer (owner, 2026-12-23):** yes.
11. **Posts of kinds not built yet.** A post's photo, video, document, link preview and text draw now (items 9, 10
    and 12). A voice note, sticker or poll shows the same labelled placeholder as in chats until items 14, 19 and
    20 are built, with no channel-only work; media download by the same automatic rule as chats.
    Recommendation: yes.
    **Answer (owner, 2026-12-23):** yes.
12. **Hands-on runs.** Recommendation: read any channel the owner follows (public posts, nothing sent); mute and
    unmute only a channel the owner names for the run, put back at the end; unfollow only a channel the owner
    follows for the run, followed again on the phone afterwards; no channel name or post in screenshots kept in the
    repository.
    **Answer (owner, 2026-12-23):** yes.

## Revisions

- 2026-12-23: the owner's answers recorded under each question (yes to every recommendation, the fork change
  included); the owner answered in the chat for items 22 to 25 together.
- 2026-12-23: accepted by the owner.
