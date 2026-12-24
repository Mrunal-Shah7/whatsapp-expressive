# Plan: the Updates tab and channel feeds

**Status:** Draft
**Triage:** [TR-067](../../triage.md) · **Spec:** [spec.md](spec.md) · **Branch:** `feature/channels-data` from
`main`; part 2 on `feature/channels-screens` (see "Two parts")
**EGM review:** not run

<!-- Status becomes: Agreed (engineer, YYYY-MM-DD) | Building | Built | Merged (PR n) | Dropped: reason.
     EGM review becomes the result line written by the egm-gate skill, or: skipped (role, YYYY-MM-DD): reason.
     It must be one of those two before the status is Agreed.
     No file changes before Agreed. Ready when someone else could build from this alone, without making a choice. -->

## Detailed Implementation Plan

### Two parts

Like items 13 to 21 ([plan 028](../028-media-send/plan.md) to [plan 036](../036-contacts-and-new-chat/plan.md)),
this plan holds only what the UI overhaul does not touch. The screens wait for step 3a (the conversation's top bar
and renderer, whose read-only mode is new here) and step 3b (the large title, toggle group, rows and nav bar, whose
dot is new here).

- **Part 1, this plan:** the probe for missed posts, the fork pull request, the bridge's new commands, events and
  records, the model types, the bridge flows, and the repositories and plain functions behind Updates and the feed.
  Nothing on screen changes, and nothing the owner can reach sends a new command.
- **Part 2, outline below, detailed after steps 3a and 3b merge:** the screens, view models, strings, navigation and
  hands-on runs. It goes back to the owner for agreement before it is built.
- **When building starts:** after the UI overhaul is done and the items this plan uses are merged (next section), in
  the owner's own Claude Code session; nothing is built in this environment (owner, 2026-12-22).

### What part 1 needs from other items

They come before this item in the build order and are built and merged first, so this plan adds none of their
pieces. If one is not merged when building starts, the builder stops and asks the owner.

- **Item 15** ([plan 030](../030-share-and-links/plan.md)): `model/ChatSearch.kt` (`matches`), Updates' search.
- **Item 17** ([plan 032](../032-chat-list-actions/plan.md)): `FfiCommand::SetMuted { chat, until_s }` (`Some(0)`
  mutes with no end, `None` unmutes) and the rule that channels never cross the chat events (`chats::crosses`).
- **Item 21** ([plan 036](../036-contacts-and-new-chat/plan.md)): `FfiCommand::FetchAvatar`, `AvatarRepository`
  (`photos`, `visit()`, `settled`), which the core already answers for channels (worker.rs 11327,
  `fetch_channel_avatar`).
- **Item 16** ([plan 031](../031-message-notifications/plan.md)): nothing is used, but its notifier reads chat
  events only; channel posts move to their own events here, so channels still never notify (spec "Notifications").
- **Item 20** ([plan 035](../035-polls-and-rich-messages/plan.md)): its poll card shows a channel poll's results
  from this plan's vote counts in part 2; part 1 only passes the counts.

### What the core and library were found to do

Checked at the fork's `android-core` f3e6f0b and whatsapp-rust 719f294 (paths in `core/zapfast/src/`;
`worker.rs` is `backend/worker.rs`). The build checks each line again before relying on it.

- **The list** (worker.rs 4443-4484): on each `Connected`, `newsletter().list_subscribed()` gives every followed
  channel's `NewsletterMetadata` (`subscriber_count: u64`, 0 when the server sends none; `verification`; `state`;
  `invite_code`; `role: Option<NewsletterRole>` with `Owner`, `Admin`, `Subscriber`, `Guest`; `muted`). The task
  sends `ChannelNames { generation, names }`, `ChannelMutes` and `ChannelPictures`; a failed list sends only
  `ChannelPictures(None)`. `ChannelNames` (9199) drops unlisted empty channels (`drop_unfollowed_empty_channels`,
  4045) and renames.
- **Pages:** `newsletter().get_messages(jid, count, before: Option<u64>)` pages backwards by server id and returns
  `NewsletterMessage { message_id: Option<MessageId>, server_id, timestamp, original_timestamp, edit, message:
  Option<wa::Message>, reactions, votes, views_count, .. }`. `edit` is `AdminEdit` (3) for an edited post and
  `AdminRevoke` (8) or `SenderRevoke` (7) for a removed one.
- **Live counts:** `subscribe_live_updates(jid)` answers the number of seconds it lasts (300 when the server names
  none); `Event::NewsletterLiveUpdate { newsletter_jid, messages }` then carries `server_id`, `reactions` and
  `votes` per post, never views.
- **Live posts** reach `ingest` (worker.rs 5440) with `MessageInfo.newsletter_server_id: Some(_)`; nothing stores
  it today. `archive_message` (6307) files them, bumps unread by the read position (`read_through`, 6376-6389) and
  emits one `Messages { older: false }`, `ChatUpdated` and, for a live unread one, `Incoming`.
- **Read:** `mark_read(chat, receipts)` (10483) with `receipts: false` moves the read position and queues the
  account-wide read sync (`queue_read_sync`, `pump_read_sync`, `mark_chat_as_read`) and sends no receipts. So the
  channel read path needs no fork code: the bridge sends `Command::MarkRead { chat, receipts: false }` for a channel
  (spec "The fork change", Read: what the caller sees is the same).
- **Mute:** `SetMuted` (9224-9250) sets the archive, emits the chat, and in `tell_phone` (2188) sends
  `set_admin_mute` then the chat-settings mute; a failure of the first is only logged, of the second only logged
  as "could not synchronize a chat preference". With no client, `tell_phone` does nothing after the archive change.
- **Leave:** `leave_group` (9809) is awaited in the worker. A channel goes through `newsletter().leave`; with no
  client or on failure it emits `Event::Error("Could not leave the channel.")` and the chat again; on success
  `finish_leave` (9859) sets `left`. The library reports a channel already left as a failure it cannot tell apart.
- **Storage:** extra tables live in their own `SCHEMA` beside `labels`, `polls` and the rest (archive.rs 596-604);
  added columns go through `MIGRATIONS` (archive.rs 248). `CHAT_COLUMNS` (238) is the one list of a chat's columns,
  read by `chat_from_row` (350).
- **Media:** `download_media` (10676) asks the phone to re-upload only when the media key is not empty; a channel
  post's media has none. The library downloads it in plain text. Whether `fetch_attachment` checks the file's hash
  for it is checked in fork step 7.

### Step 0: the probe (before the fork pull request)

Spec question 2 builds catching up only if posts missed while ZapFast was offline do not arrive by themselves.

- In the fork's clone, on a throw-away branch, `worker.rs`'s `ingest` gets one line for the probe:
  `log::info!(target: "zapfast::probe", "channel post filed")` when `info.source.chat.is_newsletter()`. No id, name
  or text (PRD F-SEC-8).
- The owner's debug build with that core, on the OnePlus: ZapFast connected, then stopped (`stop()` from the
  connection notification) for at least an hour while a channel the owner follows is known to post; then started.
  `adb logcat -s zapfast` for two minutes after `Connected`.
- **Lines seen:** missed posts arrive; `CATCH_UP_AFTER_CONNECT = false`. **None while the phone shows new posts in
  that channel:** `true`. The result goes in `build.md`; the branch is deleted, never merged.
- The owner is told before the run (it uses the real account, reads only).

### Fork requirements

One fork pull request on `Mrunal-Shah7/zapfast`, branch `android-core`, from the fork's clone (`~/src/zapfast-fork`)
(CLAUDE.md: "Bundle core changes"; this is the item's only fork change). This repository then moves its submodule
pointer once, in the bridge pull request. The fork's checks are its CI on a pull request to `android-core`
(`.github/workflows/ci.yml` and `android-core.yml`) plus `cargo test --locked --no-default-features --features
core` in `core/zapfast`. New channel code goes in two new files, `backend/worker/channels.rs` and
`archive/channels.rs`, so the shared files take only the hooks named below.

1. **Storage** (`archive/channels.rs`, `SCHEMA` run in `prepare` beside the others):

   ```sql
   CREATE TABLE IF NOT EXISTS channel_details (
       chat TEXT PRIMARY KEY,
       followed INTEGER NOT NULL DEFAULT 1,
       followers INTEGER,            -- NULL when the server sent 0 or nothing
       verified INTEGER NOT NULL DEFAULT 0,
       invite_code TEXT,
       role TEXT NOT NULL DEFAULT 'follower',   -- 'follower' | 'admin' | 'creator'
       active INTEGER NOT NULL DEFAULT 1
   );
   CREATE TABLE IF NOT EXISTS channel_posts (
       chat TEXT NOT NULL,
       server_id INTEGER NOT NULL,
       id TEXT NOT NULL,
       views INTEGER,
       reactions TEXT NOT NULL DEFAULT '[]',    -- [["👍", 412], …] in the server's order
       votes TEXT NOT NULL DEFAULT '[]',        -- [["<64 hex>", 7], …]
       PRIMARY KEY (chat, server_id)
   );
   CREATE UNIQUE INDEX IF NOT EXISTS channel_posts_by_id ON channel_posts (chat, id);
   CREATE TRIGGER IF NOT EXISTS delete_channel_posts AFTER DELETE ON messages
       WHEN OLD.chat LIKE '%@newsletter' BEGIN
       DELETE FROM channel_posts WHERE chat = OLD.chat AND id = OLD.id;
   END;
   ```

   - `Archive` functions in that file: `set_channels_listed(&self, listed: &[ListedChannel]) -> Result<Vec<ChatId>>`
     (one transaction: upserts each listed channel's row with `followed = 1` and its details, sets `followed = 0` on
     every other channel chat's row, inserting one where none exists, and `left = 0` on each listed chat; returns the
     chats whose `followed` or details changed); `set_channel_followed(chat, bool)`; `channel_post_by_server(chat,
     server_id) -> Option<String>` (the message id); `put_channel_post(chat, server_id, id)` (insert or replace the
     id); `set_channel_counts(chat, server_id, views: Option<u64>, reactions, votes) -> bool` (changed); `channel_counts(chat)
     -> Vec<PostCounts>`; `newest_channel_time(chat) -> Option<i64>` (`MAX(timestamp)` of the chat's messages).
   - `delete_chat` and the unlink wipe need nothing: the trigger and the whole-file delete cover them; a test checks
     the first.
2. **The chat row carries the channel's facts** (`model.rs`):
   `pub struct ChannelInfo { pub followed: bool, pub followers: Option<u64>, pub verified: bool, pub invite_code:
   Option<String>, pub role: ChannelRole, pub active: bool }`, `pub enum ChannelRole { Follower, Admin, Creator }`
   (`Clone, Debug, PartialEq, Eq`), and `Chat` gains `pub channel: Option<ChannelInfo>`: `None` for other chats and
   for a channel no list has named yet. `CHAT_COLUMNS` gains one last column, `(SELECT json_object('followed',
   d.followed, 'followers', d.followers, 'verified', d.verified, 'invite', d.invite_code, 'role', d.role, 'active',
   d.active) FROM channel_details d WHERE d.chat = c.id)`, which `chat_from_row` reads with `serde_json`. Every other
   `Chat { .. }` literal the compiler names (tests, `demo.rs`) gets `channel: None`.
3. **Details and followed from each list** (worker.rs 4450-4477 and `channels.rs`): the list task also sends
   `Command::ChannelsListed { generation, channels: Vec<ListedChannel> }`, before `ChannelNames`, with
   `ListedChannel { id, followers: Option<u64> (None for 0), verified: verification == Verified, invite_code, role
   (Owner → Creator, Admin → Admin, else Follower), active: state == Active }`. Its arm, with a matching generation,
   calls `set_channels_listed` and `emit_chat` for each chat it returns. A failed list changes nothing (the stored
   rows stand). `drop_unfollowed_empty_channels` stays.
4. **Pages** (`channels.rs`):
   - `Command::FetchChannelPage { chat: ChatId, before: Option<u64>, request: u64 }` and the internal
     `Command::ChannelPageFetched { chat, before, request, generation, result: Result<Vec<NewsletterMessage>, ()> }`.
   - With no client or no jid: `Event::ChannelPage { chat, request, result: Err(PageFailure::Offline) }` at once.
     Otherwise a task calls `get_messages(jid, CHANNEL_PAGE = 20, before)` inside `tokio::time::timeout(30 s)` and
     sends `ChannelPageFetched` with the connection generation; an error or the timeout is `Err(())` and logs
     `log::debug!("channel page not fetched")` (no id, no error text).
   - The arm (old generation: `Err(Failed)`): reads `newest_before = newest_channel_time(chat)`, sets the page guard
     (below), and for each post oldest first:
     - **Matched:** `channel_post_by_server(chat, server_id)`, else the post's `message_id` if a message with that id
       is stored. A matched post is `put_channel_post`ed and counts as already stored.
     - **Removed** (`edit` 7 or 8): a matched post goes through `revoke_here` (worker.rs 2315, the live revoke's path); an unmatched
       one is skipped.
     - **Otherwise** with `message: Some(m)`: a `MessageInfo { id: message_id or "nl-{server_id}", timestamp:
       original_timestamp.unwrap_or(timestamp), newsletter_server_id: Some(server_id), source: MessageSource { chat:
       jid, sender: jid, is_from_me: is_sender, .. Default }, .. Default }` and `self.ingest(&Arc::new(m), &info)`, so
       classification, edits and media fields are the live path's. An edited post (`edit` 3) that is matched is
       stored again through the same call with the stored id, which replaces its content and sets `edited`, keeping
       the stored time. (If the library's struct is `non_exhaustive`, its builder is used.)
     - Then `set_channel_counts` with the post's `views_count`, `reactions` and `votes`.
   - **The page guard,** `self.channel_page: Option<PageGuard { chat, older: bool, newest_before: Option<i64>, filed:
     Vec<String> }>`, read in `archive_message` for that chat only: it pushes the id to `filed` in place of emitting
     `Messages`, `ChatUpdated` and `Incoming`; it never unarchives; its unread rule is `!older && newest_before
     .is_none_or(|t| timestamp > t)` and the existing `read_through` rule both. So older pages are never unread and
     catching up's new posts are (spec "Older posts", AC-6, AC-14).
   - After the loop the guard is taken and the arm emits, in order: one `Messages { chat, messages: the filed and
     matched rows oldest first, older: before.is_some(), complete: false }` when any; `ChannelCounts` for the page's
     posts; `emit_chat(chat)`; `ChannelPage { chat, request, result: Ok(PageSummary { added: filed count, met_stored,
     end, oldest: Option<u64> }) }`. `end` is fewer than 20 posts; `met_stored` is any post matched, or `before` is
     `Some`, or the page's oldest time ≤ `newest_before`, or `newest_before` is `None`; `oldest` is the page's lowest
     server id.
5. **Live posts and counts** (`ingest`, `channels.rs`):
   - In `ingest`, a newsletter chat with `newsletter_server_id: Some(n)` calls `put_channel_post(chat, n, id)` after
     the message is filed.
   - `wa_events::Event::NewsletterLiveUpdate` (a new arm in `handle_wa_event`, worker.rs 4306): for each entry, `channel_post_by_server`; a known post
     gets `set_channel_counts(.., views: the stored value, reactions, votes)`; one `ChannelCounts` for the changed
     ones. Unknown server ids are ignored. Pushes that arrive after a feed stopped watching are applied all the same
     (they are true numbers).
   - `Command::WatchChannel { chat, watch: bool }`: keeps `watched: HashMap<ChatId, Instant /* renew at */>`. `true`
     emits `ChannelCounts` with every stored post of the chat (from `channel_counts`, so the feed has counts and
     server ids offline), then, when connected, spawns `subscribe_live_updates` and stores `renew at = now +
     max(duration - 30, 30) s`. The worker's 5-second tick (worker.rs 1315, `link_watch::CHECK_INTERVAL`) calls a new `renew_channel_watches()` that checks `watched` and renews when due and connected; each
     `Connected` renews every watched chat. `false` removes it; nothing is sent to WhatsApp (the subscription runs
     out by itself).
   - `Event::ChannelCounts { chat, counts: Vec<PostCounts> }`, `PostCounts { id: String, server_id: u64, views:
     Option<u64>, reactions: Vec<(String, u64)>, votes: Vec<([u8; 32], u64)> }`.
6. **Results** (`backend.rs`, `worker.rs`):
   - `Event::ChannelMuteFinished { chat, muted: bool, failure: Option<ChannelFailure> }`, `enum ChannelFailure {
     Offline, Refused }`. `SetMuted` for a channel: with no client, today's archive change stays (desktop's
     behaviour, spec "ZapFast desktop") and `Offline` is emitted. Otherwise the previous mute is kept, and the task
     runs `set_admin_mute(muted)`; on error it sends `Command::ChannelMuteSettled { chat, generation, ok: false }`;
     else the chat-settings mute, and on its error `set_admin_mute(!muted)` (the put-back, its own error only logged)
     and `ok: false`; else `ok: true`. The arm, for the newest generation of that chat: `ok: false` writes the
     previous mute back, `emit_chat`, and `Refused`; `ok: true` emits `failure: None`. Chats other than channels keep
     `tell_phone` as today.
   - `Event::LeaveFinished { chat, failure: Option<LeaveFailure> }`, `enum LeaveFailure { Offline, Refused }`, for
     groups and channels (item 22 reuses it; see "Concerns"). In `leave_group`: the no-client branch emits `Offline`
     after today's `Error`; a channel's `leave` runs inside `timeout(30 s)`; on error or timeout, a channel is checked
     with one `list_subscribed`: not listed → treated as left (spec review point 6); still listed or the check fails →
     `Refused` after today's `Error`. On success, `finish_leave`, then for a channel `set_channel_followed(chat,
     false)` and `emit_chat`, then `failure: None`.
7. **Media:** a fork test downloads a channel post's image whose `media_key` is empty from a local HTTP stub
   (as the fork's download tests do) and checks the file lands; a second gives a wrong `file_sha256` and checks the
   download fails. If either fails today, the fix goes in this pull request (spec "Media"); the build records which.
8. **ZapFast desktop:** `src/app.rs`'s `apply_backend_event` (3716) gets arms that ignore `ChannelCounts`, `ChannelPage`,
   `ChannelMuteFinished` and `LeaveFinished` if its match has no catch-all; any other exhaustive match the compiler
   names gets the same. Desktop never sends the new commands.
9. **Tests** (`worker/channels.rs` and `archive/channels.rs` test modules):
   - `listed_channels_keep_details_and_followed`, `unlisted_channel_is_unfollowed_after_restart` (a new worker on
     the same archive keeps `followed = 0`), `relisted_channel_loses_its_left_mark`, `failed_list_changes_nothing`,
     `zero_followers_is_none`;
   - `page_stores_new_posts_with_server_ids`, `page_matches_by_server_id_and_by_message_id`,
     `page_applies_edits_and_removals`, `page_keeps_first_posted_time`, `older_page_is_never_unread`,
     `newest_page_after_the_newest_stored_is_unread`, `page_never_notifies`, `page_reports_met_stored_and_end`,
     `page_without_a_connection_is_offline`, `old_generation_page_fails`;
   - `live_post_keeps_its_server_id`, `live_update_changes_counts`, `watch_sends_stored_counts`,
     `watch_renews_and_stops`;
   - `channel_read_sends_no_receipts` (`MarkRead { receipts: false }` on a channel: read position moved, sync queued,
     no receipt ids);
   - `channel_mute_reports_success`, `channel_mute_refused_puts_the_archive_back`,
     `half_done_mute_is_put_back` (second call fails: `set_admin_mute(!muted)` sent), `channel_mute_offline_reports`;
   - `leave_reports_offline_refused_and_done`, `leave_of_an_unlisted_channel_counts_as_done`,
     `leaving_unfollows`;
   - `deleting_a_post_removes_its_counts`; the media tests of requirement 7.
   The server calls go through the worker's existing test client seams (the fork's other newsletter tests use
   `create_iq_test_client`); the builder picks the seam the compiler allows.

Nothing else in the core changes. Existing commands this item uses: `OpenChat` and `LoadOlder` (the archive's pages,
which a channel uses like any chat), `MarkRead`, `SetMuted`, `LeaveGroup { chat, archive }`, `FetchAvatar`,
`Download`, `CancelDownload`.

### Bridge contract (`rust/zapfast-ffi/src/`)

- **`api.rs`, commands** (each `Debug` arm prints the variant name and only the flags shown; never an id):
  - `MarkChannelRead { chat: String }` → `Command::MarkRead { chat, receipts: false }`;
  - `FetchChannelPage { chat: String, before: Option<u64>, request: u64 }` → the core's; Debug
    `FetchChannelPage(newest)` or `FetchChannelPage(older)`;
  - `WatchChannel { chat: String, watch: bool }`; Debug `WatchChannel(true)` or `(false)`;
  - `LeaveGroup { chat: String, archive: bool }` → `Command::LeaveGroup`, if item 22 has not added it (whichever
    is built first adds it; this plan always sends `archive: false`).
- **`api.rs`, records:**
  - `FfiChannel { id: String, name: String, last_activity_ms: i64, unread: u32, marked_unread: bool, muted: bool,
    last: Option<FfiLastMessage>, details: Option<FfiChannelDetails> }`; `muted` is `muted_until.is_some()` at the
    time of mapping (a channel mute has no end).
  - `FfiChannelDetails { followers: Option<u64>, verified: bool, invite_code: Option<String>, role: FfiChannelRole,
    active: bool }`, `enum FfiChannelRole { Follower, Admin, Creator }`.
  - `FfiPostCounts { message_id: String, server_id: u64, views: Option<u64>, reactions: Vec<FfiReactionCount>,
    votes: Vec<FfiVoteCount> }`, `FfiReactionCount { emoji: String, count: u64 }`, `FfiVoteCount { option_hash:
    String /* 64 lower-case hex */, count: u64 }`.
  - `FfiPageSummary { added: u32, met_stored: bool, end: bool, oldest: Option<u64> }`, `enum FfiPageFailure {
    Offline, Failed }`, `enum FfiChannelFailure { Offline, Refused }` (used for mute and leave).
  - Records derive `uniffi::Record, Clone, PartialEq, Eq`, enums `uniffi::Enum, Clone, Copy, Debug, PartialEq, Eq`,
    as `FfiEvent` derives `PartialEq, Eq`. `FfiChannel`, `FfiChannelDetails`, `FfiPostCounts`,
    `FfiReactionCount` and `FfiVoteCount` join `redacted_debug!`.
- **`api.rs`, events**, each with an arm in `FfiEvent`'s hand-written `Debug`:
  - `Channels { channels: Vec<FfiChannel> }` (Debug: the count), `ChannelUpdated { channel: FfiChannel }`,
    `ChannelRemoved { id: String }` (Debug: variant only);
  - `ChannelPosts { channel: String, posts: Vec<FfiMessage>, older: bool, complete: bool }`, `ChannelPostUpdated {
    post: FfiMessage }`, `ChannelPostRemoved { channel: String, id: String }` (Debug: counts and flags);
  - `ChannelCounts { channel: String, counts: Vec<FfiPostCounts> }` (Debug: the number of posts);
  - `ChannelPage { channel: String, request: u64, summary: Option<FfiPageSummary>, failure: Option<FfiPageFailure> }`
    (exactly one is set; Debug: the request, `added`, the flags or the failure);
  - `ChannelMuteFinished { channel: String, muted: bool, failure: Option<FfiChannelFailure> }`;
  - `LeaveFinished { chat: String, failure: Option<FfiChannelFailure> }` (if item 22 has added it, its shape is used
    and this list's line drops).
- **`chats.rs`, channels:** `pub(crate) fn followed(chat: &Chat) -> bool`: `chat.is_channel() && !chat.left &&
  chat.channel.as_ref().is_none_or(|info| info.followed)`; `channel(chat: Chat) -> FfiChannel`, filling `last` with
  the existing `last_message`.
- **`map.rs`, the split filter:** `shown()` (541) stays for message, removal, clear, draft and outbox events (chats
  only). A new `media_shown(chat)` (not status) is used for `DownloadProgress`, `Media` and `ChatMedia`, so a
  channel's downloads reach the media repository, which is keyed by chat already.
- **`map.rs`, events:**
  - `Event::Chats(list)` and `BlocklistMapped { chats, .. }` → today's event, then `Channels` with every `followed`
    chat in the list (`map::events` returns both). `ChatUpdated(chat)` for a channel → `ChannelUpdated` when
    `followed`, else `ChannelRemoved`; `ChatRemoved { chat }` for a channel id → `ChannelRemoved`.
  - `Messages` for a channel → `ChannelPosts`; `MessageUpdated` → `ChannelPostUpdated`; `MessageDeleted` →
    `ChannelPostRemoved`; `Incoming` for a channel → nothing (it is never sent by a page; a live one is dropped, so
    channels never notify).
  - `ChannelCounts`, `ChannelPage`, `ChannelMuteFinished`, `LeaveFinished` → their events, hashes as hex.
  - `Event::Error("Could not leave the channel.")` → nothing (`LeaveFinished` says it). The group text stays for
    item 22.
  - `exposed` adds `FetchChannelPage`, `WatchChannel` and `LeaveGroup`; `ChannelsListed`, `ChannelPageFetched` and
    `ChannelMuteSettled` stay unexposed. Its doc list names change 039.
- **Tests (`tests.rs`):** `channel_commands_are_exposed_and_map` (incl. `MarkChannelRead` → `receipts: false`);
  `channels_cross_on_their_own_event` (a full list with chats and channels gives `Chats` without channels and
  `Channels` with only followed ones; not listed yet counts as followed; left or unfollowed does not);
  `channel_update_and_removal_map`; `channel_posts_never_reach_chats` (`Messages`, `MessageUpdated`,
  `MessageDeleted`, `Incoming`); `channel_media_events_cross`; `counts_page_mute_and_leave_map` (incl. counts in the
  millions and hex hashes); `leave_error_text_is_not_passed_on`; `debug_hides_channel_fields` (every new command,
  event and record: no id, name, invite code, text or count). Existing tests that build `Chat` get `channel: None`.

### The model types (`:core:model`)

`main/.../core/model/Channels.kt`, new. Every `toString` hides ids, names, links, invite codes, texts and counts:

```kotlin
data class ChannelSummary(
    val id: ChatId, val name: String, val lastActivityMs: Long, val unread: Int, val markedUnread: Boolean,
    val muted: Boolean, val last: LastMessage?, val details: ChannelDetails?,
) { val hasUnread: Boolean get() = unread > 0 || markedUnread } // "ChannelSummary(unread=…, muted=…)"
data class ChannelDetails(
    val followers: Long?, val verified: Boolean, val inviteCode: String?, val role: ChannelRole, val active: Boolean,
) { val link: String? get() = inviteCode?.let { "https://whatsapp.com/channel/$it" } }
enum class ChannelRole { Follower, Admin, Creator }
data class ReactionCount(val emoji: String, val count: Long)
data class VoteCount(val optionHash: String, val count: Long)
data class PostCounts(
    val messageId: String, val serverId: Long, val views: Long?, val reactions: List<ReactionCount>,
    val votes: List<VoteCount>,
)
data class ChannelCountsEvent(val channel: ChatId, val counts: List<PostCounts>)
sealed interface PageOutcome {
    data class Added(val added: Int, val metStored: Boolean, val end: Boolean, val oldest: Long?) : PageOutcome
    data object NotConnected : PageOutcome
    data object Failed : PageOutcome
}
data class ChannelPageAnswer(val channel: ChatId, val request: Long, val outcome: PageOutcome)
enum class ChannelFailure { NotConnected, Refused }
data class ChannelMuteAnswer(val channel: ChatId, val muted: Boolean, val failure: ChannelFailure?)
data class LeaveAnswer(val chat: ChatId, val failure: ChannelFailure?)

// The repositories' own types:
enum class ChannelFilter { All, Unread, Muted }
enum class FirstLoad { Shown, Loading, Failed, NoPosts, NotConnected }
enum class TopState { Idle, Loading, Failed, NotConnected, End }
data class ChannelFeed(
    val posts: List<ChatMessage> = emptyList(), val counts: Map<String, PostCounts> = emptyMap(),
    val first: FirstLoad = FirstLoad.Loading, val top: TopState = TopState.Idle, val unreadFrom: String? = null,
)
enum class MuteResult { Changed, NotConnected, Failed }
data class MuteAllResult(val changed: Int, val failed: Int) // failed > 0 shows "Couldn't change n channels"
enum class UnfollowResult { Unfollowed, NotConnected, Failed }
```

`unread` mirrors `FfiChannel.unread` saturated to `Int`; `followers`, `views` and counts map `u64` to `Long` with
`coerceAtMost(Long.MAX_VALUE)`.

### Bridge flows (`CoreBridge`, `RealCoreBridge`)

- **`channels: StateFlow<Map<ChatId, ChannelSummary>?>`**: null until the first `Channels`; `Channels` replaces it,
  `ChannelUpdated` puts, `ChannelRemoved` removes; reset to null where `chats` resets (stop, unlink, logged out).
- **`channelFeed: SharedFlow<ConversationEvent>`**: `ChannelPosts` → `ConversationEvent.Page`, `ChannelPostUpdated`
  → `Updated`, `ChannelPostRemoved` → `Removed`, the messages through the conversation's `FfiMessage.toModel()`
  (ConversationMappers.kt 72). `channelCounts: SharedFlow<ChannelCountsEvent>`, `channelPages:
  SharedFlow<ChannelPageAnswer>`, `channelMutes: SharedFlow<ChannelMuteAnswer>`, `leaves: SharedFlow<LeaveAnswer>`:
  not replayed, `extraBufferCapacity = CONVERSATION_BUFFER`, `SUSPEND`, emitted with `runBlocking { emit }` on the
  event thread as `conversation` is.
- Downloads of channel media reach `media` as any chat's do (the bridge's `media_shown`).
- **`FakeCoreBridge`** (`:core:testing`) gets each as a `MutableStateFlow` or `MutableSharedFlow` and records sent
  commands as today; `FakeChannels` builders give the fake core's cases (spec "Bridge"): no older posts, a gap,
  failure, not connected, a refused mute, a refused unfollow, a channel you run, no link, counts in the millions.

### Plain functions (`data/channels/ChannelRules.kt`, no Android types)

- `order(channels: Collection<ChannelSummary>): List<ChannelSummary>`: with a post (`last != null`) by
  `lastActivityMs` descending, ties by `id.value`; then those with no post by name (`Collator` for `Locale.ROOT`,
  then id).
- `filter(list, filter)`: `Unread` keeps `hasUnread`; `Muted` keeps `muted`.
- `search(list, query)`: blank keeps all; else `ChatSearch.matches(displayName(it), query)`.
- `displayName(c) = c.name.ifBlank { "Channel" }` (the string resource in part 2 passes the word in).
- `navDot(channels: Map<ChatId, ChannelSummary>?) = channels.orEmpty().values.any { it.hasUnread && !it.muted }`.
- `topReactions(counts: List<ReactionCount>): List<ReactionCount>`: count descending, stable (server order on ties),
  first 3. A removed post (`MessageContent` deleted) gets none (part 2 checks the content).
- `followerLine(details)`: null when `details == null` or `followers == null`.
- `data/channels/ShortCount.kt`: `fun shortCount(n: Long, locale: Locale): String =
  NumberFormatter.withLocale(locale).notation(Notation.compactShort()).precision(Precision.maxFraction(1)
  .withMaxDigits(3)).roundingMode(RoundingMode.DOWN).format(n).toString()` (`android.icu.number`, API 30+; the app's
  minimum is 31), so 12,480 gives "12.4K", 99,999 "99.9K", 999,999 "999K", 1,250,000 "1.2M" (spec "A short count").
  `fullCount(n, locale)` with `NumberFormat.getIntegerInstance(locale)` for TalkBack.

### Updates (`data/channels/ChannelRepository.kt`)

`interface ChannelRepository`, `@Singleton class DefaultChannelRepository @Inject constructor(bridge: CoreBridge,
@ApplicationScope scope: CoroutineScope, @ChannelDispatcher dispatcher: CoroutineDispatcher, clock: Clock)`; its
state is touched only on `dispatcher` (`Dispatchers.Default.limitedParallelism(1)`), bound with `@Binds` in
`DataModule` as the other repositories are.

- **`val channels: StateFlow<List<ChannelSummary>?>`**: `bridge.channels` with the pending mutes laid over, through
  `order`; null until the first list. **`val navDot: StateFlow<Boolean>`**.
- **`suspend fun mute(id, muted): MuteResult`:** not connected (`bridge.state` link `Connected` or `Syncing`, item
  17's word) → `NotConnected`, nothing sent. Else the overlay `pending[id] = muted` at once, then
  `bridge.send(SetMuted(id, if (muted) 0L else null))`, collecting `channelMutes` for `id` from before the send
  (`onSubscription`). The answer clears the overlay: `failure == null` → `Changed`; else `Failed` (the core already
  put the archive back). No answer in 30 s (`MUTE_ANSWER_LIMIT`) → overlay cleared, `Failed`. A second tap on the
  same channel while one waits is ignored (`Changed` is not returned twice).
- **`suspend fun muteAll(muted): MuteAllResult`:** the followed channels whose `muted != muted`; not connected →
  `NotConnected` (part 2 shows the words; `MuteAllResult` is wrapped in a result type
  `sealed interface MuteAllOutcome { NotConnected; Done(result) }`). Every target's overlay is set at once; the
  `SetMuted` commands go one at a time, the next after the previous answer or 500 ms, whichever is later
  (`MUTE_ALL_PACE`), so 40 channels take about 20 s and WhatsApp sees two calls per channel at that pace. Each
  answer clears its overlay; the result counts failures for the one snackbar. A disconnect mid-run marks the rest
  `Failed` with their overlays cleared.
- **`suspend fun unfollow(id): UnfollowResult`:** not connected → `NotConnected`; a channel whose role is `Creator`
  → `Failed` (part 2 never offers it). Else `bridge.send(LeaveGroup(id, archive = false))`, collecting `leaves` for
  `id` from before the send, with no timer of its own (the core always answers, its leave has a 30 s limit):
  `failure == null` → `Unfollowed` (the core has already sent `ChannelRemoved`); else `Failed`.
- **`fun openChannel(id): ChannelSummary?`** for the feed's top bar: `channels.value` lookup.

### The feed (`data/channels/ChannelFeedRepository.kt`, `ChannelFeedStore.kt`)

`interface ChannelFeedRepository { fun feed(id): StateFlow<ChannelFeed>; fun open(id); fun close(id); fun
loadOlder(id); fun retry(id) }`, `@Singleton class DefaultChannelFeedRepository @Inject constructor(bridge,
@ApplicationScope scope, @ChannelDispatcher dispatcher, requests: RequestIds)`; per open channel a
`ChannelFeedStore` that wraps item 9's `ConversationStore` (its `Page`, `Updated`, `Removed` merging by id and time)
and adds `counts: Map<String, PostCounts>`, `serverIds: Map<String, Long>`, `first`, `top`, `gapOpen`, `gapPages`
and `boundaryMs`. Reference-counted like `DefaultConversationRepository` (rotation keeps one open).

- **`open(id)`, first reference:** `unreadAtOpen = channels.value?.get(id)?.unread ?: 0`; sends `OpenChat(id)` (the
  archive's newest page), `WatchChannel(id, true)`, `MarkChannelRead(id)`; connected → `FetchChannelPage(id, null,
  request)`, `first = Loading`, `top = Idle`; not connected → `first` waits for the archive page: posts → `Shown`,
  none → `NotConnected`. `unreadFrom = ConversationStore.unreadStart(posts, unreadAtOpen)` once, from the first
  archive page (spec "Opening").
- **The newest page's answer:** `Added`: posts → `first = Shown`; `added == 0 && end` with nothing stored → `NoPosts`.
  `!metStored && !end` → the gap is open: `boundaryMs` = the oldest time the server pages gave, the feed's `posts`
  are only those with `timeMs >= boundaryMs` (stored posts below the gap are held back, so no gap is ever shown),
  and the next page `FetchChannelPage(id, oldest, request)` goes at once, up to `GAP_PAGES = 10` pages per opening
  (200 posts). A met or ended page closes the gap and shows everything. After 10, the gap stays open and scrolling
  up continues it through `loadOlder`. `Failed` → `first = Failed` when nothing is shown, else `top = Failed`.
  `NotConnected` → as not connected at open.
- **`loadOlder(id)`** (part 2 calls it within a screen of the oldest shown post): ignored while `top` is `Loading`
  or `End`. A gap still open → the next gap page. Else the archive is not complete → `LoadOlder(chat, oldest's time,
  oldest's id)` (the archive pages first, offline too); complete → `top = Loading` and `FetchChannelPage(id, before
  = the lowest server id in serverIds, request)`; when no stored post has one, `before = null` and the gap rule
  walks down from the newest. Not connected → `top = NotConnected`; the store remembers it and the repository sends
  the page again on the next `Connected` if the feed is still open with `top == NotConnected`. The answer: `end` →
  `top = End` (no more asks this visit); `Added` → `Idle`; `Failed` → `Failed`.
- **`retry(id)`:** `first == Failed` → the newest page again; `top == Failed` → `loadOlder` again.
- **Live:** `channelFeed` events for an open channel go to its store; `channelCounts` merge into `counts` (and
  `serverIds`); a live incoming post while open sends `MarkChannelRead(id)` once per second at most (spec "Read
  state").
- **`close(id)`, last reference:** `WatchChannel(id, false)`; the store is dropped after 30 s (process death and
  rotation keep the scroll in part 2's saved state, not here).
- Answers are matched by `request` (`RequestIds`, an `AtomicLong` counter); an answer for a request this store did
  not send is ignored.

### Catching up (`data/channels/ChannelCatchUp.kt`)

`@Singleton class ChannelCatchUp @Inject constructor(bridge, channels: ChannelRepository, feeds:
ChannelFeedRepository, @ApplicationScope scope, @ChannelDispatcher dispatcher)`, started by the application in
part 2. With `CATCH_UP_AFTER_CONNECT` (`ChannelRules.kt`, set from step 0) false, `start()` returns at once.

- On each move to `Connected`: waits for the next `channels` change or 10 s, then for each followed channel in
  `order`, skipping one whose feed is open, sends `FetchChannelPage(id, null, request)`, waits for its answer (60 s
  at most), then 2 s (`CATCH_UP_PACE`), then the next. A disconnect ends the round; a new connection starts a new
  one. Gaps are not filled here: the feed fills them when opened.
- 40 channels take about 1.5 minutes. The page's new posts newer than the stored ones are unread (fork requirement
  4), so the rows and the nav dot catch up.

### Logging

`toString`s of every new type hide what PRD F-SEC-8 lists; the repositories log only counts and outcomes
(`"channel page added=3 end=false"`, `"mute all changed=12 failed=1"`). A test per type checks its `toString`.

### Files that change

| File | Change |
|---|---|
| `core/zapfast` | submodule pointer moved once, to the fork pull request's merge |
| `rust/zapfast-ffi/src/api.rs` | the commands, records and events above |
| `rust/zapfast-ffi/src/map.rs` | the commands, the split filter, the channel events, `exposed` |
| `rust/zapfast-ffi/src/chats.rs` | `followed`, `channel` |
| `rust/zapfast-ffi/src/tests.rs` | the tests above; `channel: None` in existing `Chat` literals |
| `android/core/model/src/main/.../model/Channels.kt` | new: the types above |
| `android/core/bridge/.../CoreBridge.kt`, `RealCoreBridge.kt` | the flows above |
| `android/core/bridge/.../ChannelMappers.kt` | new: `FfiChannel`, `FfiPostCounts`, page, mute and leave answers to model types |
| `android/core/testing/.../FakeCoreBridge.kt`, `FakeChannels.kt` | the fakes |
| `android/core/data/.../channels/ChannelRules.kt`, `ShortCount.kt` | new: the plain functions |
| `android/core/data/.../channels/ChannelRepository.kt` | new |
| `android/core/data/.../channels/ChannelFeedRepository.kt`, `ChannelFeedStore.kt` | new |
| `android/core/data/.../channels/ChannelCatchUp.kt`, `ChannelQualifiers.kt` | new: catching up; `@ChannelDispatcher`, `RequestIds` |
| `android/core/data/.../DataModule.kt` | the bindings and the dispatcher |
| tests beside each (`src/test/...`) | see "Proof" |
| `docs/system-review/07-updates.md`, `10-platform.md` | the bridge contract and the new data layer |
| `docs/changes/039-updates-and-channels/build.md` | new: step 0's result, the fork findings, what was not checked |

Migrations: the three `CREATE … IF NOT EXISTS` statements of fork requirement 1 (an existing archive gets empty
tables; channels with no row count as followed until the next list) and the `chats` read's new column. Nothing in
the app's own stores.

### Order of work

1. **Step 0, the probe** (owner's session, the phone): records `CATCH_UP_AFTER_CONNECT`.
2. **The fork pull request** (`feature/channel-pages` in the fork), requirements 1 to 9 with their tests; the fork's
   CI green; merged in the fork by the owner. It rebases on any fork pull request of items 13 to 23 merged before it
   (see "Concerns").
3. **`feature/channels-data`, the bridge:** the pointer move, `api.rs`, `chats.rs`, `map.rs`, `tests.rs`; Rust checks
   in WSL (`cargo fmt`, `clippy -D warnings`, `cargo test`); `wsl-build-core.ps1`.
4. **Same branch, Kotlin:** `Channels.kt` and its tests; `ChannelMappers.kt`, the flows and the fakes; then
   `ChannelRules`, `ShortCount`; then `ChannelRepository`, `ChannelFeedStore` and `ChannelFeedRepository`, then
   `ChannelCatchUp`, each with its tests, module first (`:core:data:testDebugUnitTest :core:data:detekt`), then the
   full `spotlessCheck detekt lint test verifyRoborazziDebug`. No screen and no caller: nothing reaches the owner.
5. `build.md`, the system reviews, the pull request; merged on green CI under the standing go-ahead.

### Risks

- **The page guard in `archive_message`** is a shared path: a missed branch could stop live chat messages from
  emitting. Tests `page_never_notifies` and the fork's existing ingest tests (unchanged and passing) catch it; the
  guard is checked by chat id, so other chats never see it. Riskiest step: 2.
- **Matching posts:** a post stored before this change has no server id; the page path matches it by message id,
  and a post the library gives no message id is stored as `nl-{server_id}`. If the library later gives an id for the
  same post, the server id match finds it first, so it is never stored twice (`page_matches_by_server_id_and_by_message_id`).
- **Rate limits:** a feed opening sends 1 page (up to 11 with a gap), each scroll up 1, the count watch 1 per 4.5
  minutes while on screen, catching up 1 per channel 2 s apart, "Mute all" 2 calls per channel 500 ms apart. A
  refused request shows "Try again"; no request repeats by itself except the renewal.
- **Unfollow and mute are real** on the account: only the hands-on run of part 2 sends them, on a channel the owner
  names (AC-24); part 1's tests use the fake core and the fork's test client.
- **The leave check:** a channel the server still lists after a failed leave is `Refused`; if `list_subscribed`
  itself fails, `Refused` too, so a leave that did succeed may read as failed once; the next list removes it.
- **Desktop:** the mute put-back and the offline `ChannelMuteFinished` are the only desktop-visible changes (spec
  question 8); the fork's own tests and its CI cover desktop builds.

### Proof

| Criterion | Shown by |
|---|---|
| AC-1 (data) | `ChannelRulesTest.orderNewestFirstTiesByIdNoPostLast`, `.noNameIsChannel`; `ChannelRepositoryTest.emptyListAndRemovals`; fork `listed_channels_keep_details_and_followed`, `unlisted_channel_is_unfollowed_after_restart`, `relisted_channel_loses_its_left_mark` |
| AC-2 (data) | `ChannelSummaryTest.hasUnread`; screens in part 2 |
| AC-3, AC-4 (data) | `ChannelRulesTest.filters`, `.searchIsCaseAndAccentBlind`, `.searchIgnoresPosts` |
| AC-5 | `ChannelRepositoryTest.muteAllPacesAndCountsFailures`, `.muteAllNotConnected`, `.refusedOneGoesBack` |
| AC-6 | `ChannelRulesTest.navDot` (unmuted unread, read, muted, muted while unread); `ChannelCatchUpTest.newerPostsLightTheDot`; fork `newest_page_after_the_newest_stored_is_unread` |
| AC-7 | `ChannelFeedRepositoryTest.opensAtUnread`, `.firstLoadStates`, `.gapIsFilledAndHiddenUntilMet`, `.overlapNeverTwice`; fork `page_matches_by_server_id_and_by_message_id`, `page_reports_met_stored_and_end` |
| AC-8 (data) | `ShortCountTest` (999, 1,000, 2,000, 12,480, 99,999, 100,000, 999,999, 1,250,000, in English and one other locale); `ChannelRulesTest.followerLine` (unknown, 0) |
| AC-9 (data) | fork `page_applies_edits_and_removals`, `page_keeps_first_posted_time` |
| AC-10, AC-11 (data) | `ChannelRulesTest.topReactions` (none, one, five with ties); `ChannelFeedRepositoryTest.countsMerge` |
| AC-13 | `ChannelFeedRepositoryTest.olderFromArchiveThenServer`, `.endStopsAsking`, `.failedThenRetry`, `.notConnectedThenConnected` |
| AC-14 | fork `older_page_is_never_unread`, `page_never_notifies`; `channel_posts_never_reach_chats` |
| AC-15 (data) | `ChannelFeedRepositoryTest.liveAndCounts`, `.closeStopsWatching`; fork `live_update_changes_counts`, `watch_renews_and_stops` |
| AC-16 | `ChannelFeedRepositoryTest.openMarksRead`, `.liveWhileOpenMarksRead`; fork `channel_read_sends_no_receipts` |
| AC-17 | `ChannelRepositoryTest.muteChangedNotConnectedFailedTimeout`; fork `channel_mute_refused_puts_the_archive_back`, `half_done_mute_is_put_back` |
| AC-19 (data) | `ChannelRepositoryTest.unfollowAgreedRefusedNotConnectedCreator`; fork `leave_of_an_unlisted_channel_counts_as_done`, `leaving_unfollows` |
| AC-20 (data) | `ChannelDetailsTest.roleAndActive`; `ChannelFeedRepositoryTest.suspendedHasNoOlderPosts` (`active == false` → `top = End` at once) |
| AC-21 | the bridge tests above |
| AC-22 | the fork's tests above; its CI |
| AC-25 (data) | `ChannelsToStringTest`, `debug_hides_channel_fields` |
| AC-12, AC-18, AC-23, AC-24 | part 2 |

Commands: CLAUDE.md's Rust checks, `.\gradlew spotlessCheck detekt lint test verifyRoborazziDebug` (no image
changes in part 1), `node scripts/check-docs.mjs`. Hands-on: step 0 only in part 1; the journeys and their way back
(mute then unmute, unfollow then follow again on the phone) are part 2's.

### Part 2 (outline; detailed after steps 3a and 3b merge)

- `feature:updates`: `UpdatesRoute`/`UpdatesScreen` (title row, search field, toggle group, rows, empty state,
  menu), `ChannelRoute`/`ChannelScreen` (top bar, the renderer's read-only mode, view counts, reaction pills, the
  bottom bar and share button, the menu and the Unfollow dialog), their view models and strings.
- `core:designsystem`: the renderer's read-only setting (step 3a's), the nav bar's dot (step 3b's), the count-only
  reaction pill (item 11's), each a wrapper change with screenshot tests.
- The app: navigation to Updates and the feed, the share sheet, `ChannelCatchUp.start()`.
- Screenshot tests light and dark (AC-1, 2, 6, 8 to 11, 20), UI tests (AC-9, 12, 18, 23), the TalkBack pass, and
  the hands-on run of AC-24 on channels the owner names.

### Rejected alternatives

- **A new `channel_posts` column set on `messages`:** desktop reads that table; a table of its own leaves desktop's
  rows untouched and is dropped with its posts by the trigger.
- **New core events for the channel list:** the chat row carrying `channel` lets the bridge build `Channels` from
  the events the core already sends, with no second list to keep in step.
- **A fork read command for channels:** `MarkRead { receipts: false }` already does it.
- **Filling the gap without limit at open:** a channel offline for weeks could ask dozens of pages at once; 10 per
  opening, then by scrolling, keeps "no gap" with a bounded burst.
- **Counts on `ChatMessage`:** they change far more often than messages; a separate map keeps message equality and
  the renderer's skips intact.
- **An app timer for unfollow:** the core always answers; a timer could report a failure for a leave that worked
  (spec review point 6).

## Concerns

- **Fork pull request order:** items 13, 14, 16, 18, 19, 20 and 21 have agreed fork pull requests, and item 23's
  spec adds one, in `src/backend.rs`, `src/backend/worker.rs` and `src/model.rs`. They come before this item in the
  build order (row 24 follows row 23); this one rebases on whichever are merged, adding beside theirs. Items 22 and 25
  come after and rebase on this one. When two are built with no merge between them, the owner may move the pointer
  once for both, and says so under "Decided while building".
- **Item 22's leave answer:** item 22's spec (PR 99, not merged) asks for typed leave answers. `LeaveFinished` here
  covers groups and channels; item 22's plan should reuse it, and its group-only cases (Exit and delete) add to it.
  If item 22 is built first, its shape is used and this plan's line drops ("Bridge contract").
- **The probe** needs a channel that posts during the hour ZapFast is stopped; if none does, the owner picks a busy
  channel to follow first, or the result is "not known" and the owner decides (question 3).
- **TRD §5.3**, "Channels" row, proposed words for the owner: "Channels | `ChannelsListed` (details and followed),
  `FetchChannelPage`, `WatchChannel`, `MarkRead { receipts: false }`, `SetMuted`, `LeaveGroup` (change 039) | chat
  rows with `channel`, `ChannelCounts`, `ChannelPage`, `ChannelMuteFinished`, `LeaveFinished`, channel messages on
  their own bridge events | F-UPD-*", with the [VERIFY@M0] tag removed.
- **DESIGN §11**, proposed words for the owner: Updates: "… channel rows (…) → empty state when no channel is
  followed (`campaign`, 'Follow channels from WhatsApp on your phone, and they show up here.') …"; Channel: "… feed
  bubbles at 90% width with a view count (`visibility`) on every post that has one …; in a channel you run the pill
  reads 'Post from WhatsApp on your phone'".

## Questions for the owner

1. **EGM review of this plan.** Run it before you agree (installed for this session only)? Recommendation: run it;
   the plan adds a fork change with a shared code path (the page guard) and four tables' worth of new state.
2. **Filling a gap.** When a channel has many posts you missed, opening it fetches up to 10 pages (200 posts) at
   once and hides older stored posts until the pages meet them; past that, scrolling up keeps fetching. Agree?
   Recommendation: yes; it keeps "no gap" without a long burst of requests.
3. **The probe for catching up.** Before the fork change, a throw-away build on your phone logs (count only) whether
   posts you missed while ZapFast was stopped for an hour arrive by themselves; that decides whether catching up is
   switched on. Run it in your build session? Recommendation: yes; it reads only.
4. **Pace.** "Mute all channels" changes one channel every half second (about 20 s for 40), and catching up asks one
   channel every 2 seconds. Agree? Recommendation: yes; slower than WhatsApp's own app, so less likely to be refused.
5. **TRD and DESIGN words.** Should the bridge pull request change TRD §5.3's Channels row and DESIGN §11's two lines
   to the words in "Concerns"? Recommendation: yes, in that pull request, so the documents match what is built.

## Decided while building

None.
