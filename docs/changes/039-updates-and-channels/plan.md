# Plan: the Updates tab and channel feeds

**Status:** Agreed (owner, 2026-12-24)
**Triage:** [TR-067](../../triage.md) · **Spec:** [spec.md](spec.md) · **Branch:** `feature/channels-data` from
`main`; part 2 on `feature/channels-screens` (see "Two parts")
**EGM review:** plan 2026-12-24: 3 blocker, 17 major, 17 nit; 36 fixed, 0 contested, 1 escalated, 0 declined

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
- **Leave:** `leave_group` (9809) is awaited in the worker loop, so every other command waits on it. A channel goes through `newsletter().leave`; with no
  client or on failure it emits `Event::Error("Could not leave the channel.")` and the chat again; on success
  `finish_leave` (9859) sets `left`. The library reports a channel already left as a failure it cannot tell apart.
- **Tests:** the fork's worker tests run an unconnected `Bot` (worker.rs 15425-15437); the library's server fakes
  (`create_iq_test_client`, test_utils.rs 661) are `pub(crate)` and test-only, so the fork cannot use them. The
  library offers `NewsletterMessage::builder()` for host code (newsletter.rs 354-357).
- **Storage:** extra tables live in their own `SCHEMA` beside `labels`, `polls` and the rest (archive.rs 593-601);
  added columns go through `MIGRATIONS` (archive.rs 248). `CHAT_COLUMNS` (238) is the one list of a chat's columns,
  read by `chat_from_row` (350).
- **Media:** `download_media` (10676) asks the phone to re-upload only when the media key is not empty; a channel
  post's media has none. The library downloads it in plain text. Whether `fetch_attachment` checks the file's hash
  for it is checked in fork requirement 7.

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
core` in `core/zapfast`. New channel code goes in two new files, `src/backend/worker/channels.rs` and
`src/archive/channels.rs`, so the shared files take only the hooks named below.

**How the server is kept out of the tests.** The fork's worker tests run an unconnected `Bot` that never answers a
server call, and the library's own server fakes (`create_iq_test_client`) are private to it. So every server call
this plan adds runs in a spawned task that sends its result back as an internal command, and the tests drive those
internal commands directly, as `ChannelPageFetched` built with the library's `NewsletterMessage::builder()`
(newsletter.rs 354-357). The server sequences themselves (the two mute calls and the put-back, leave and its
check, the watch renewal call) are thin functions over `client.newsletter()` with no test of their own; part 2's
hands-on run (AC-24) is their proof.

1. **Storage** (`src/archive/channels.rs`, its `SCHEMA` run in `prepare` beside the others, archive.rs 593-601):

   ```sql
   CREATE TABLE IF NOT EXISTS channel_details (
       chat TEXT PRIMARY KEY,
       followed INTEGER NOT NULL DEFAULT 1,
       followers INTEGER,            -- NULL when the server sent 0 or nothing
       verified INTEGER NOT NULL DEFAULT 0,
       invite_code TEXT,
       role TEXT NOT NULL DEFAULT 'follower',   -- 'follower' | 'admin' | 'creator'
       active INTEGER NOT NULL DEFAULT 1,
       gap_before INTEGER,           -- server id the next gap page fetches before; NULL when no gap is open
       gap_floor INTEGER             -- newest stored post time (seconds, as `messages.timestamp`) when the gap opened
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

   - `Archive` functions in that file:
     - `set_channels_listed(&self, listed: &[ListedChannel]) -> Result<Vec<ChatId>>`, one transaction: for each listed
       channel, `ensure_chat(id, name)` (archive.rs 649) so a followed channel with no post still has a chat row,
       an upsert of its `channel_details` row with `followed = 1` and its details, and `left = 0` on its chat; then
       `followed = 0` on every other `@newsletter` chat's row, inserting one where none exists. Returns the chats
       whose row was created, or whose `followed` or details changed.
     - `set_channel_followed(chat, bool)`; `channel_gap(chat) -> Option<(u64, i64)>`; `set_channel_gap(chat,
       Option<(u64, i64)>)`.
     - `channel_post_by_server(chat, server_id) -> Option<String>` (the message id); `put_channel_post(chat,
       server_id, id)` (insert, or replace the id); `set_channel_counts(chat, server_id, views: Option<u64>,
       reactions, votes) -> bool` (changed); `channel_counts(chat) -> Vec<PostCounts>`; `newest_channel_time(chat,
       except: &HashSet<String>) -> Option<i64>` (`MAX(timestamp)` of the chat's messages whose id is not in
       `except`, in seconds like the column).
     - Existing calls used as they are: `message(chat, id)` (2656) for the match by message id,
       `set_edited_content(chat, id, content, mentions)` (2887) for edits.
   - `purge_chat_rows` (2347) also deletes the chat's `channel_details` and `channel_posts` rows, so `delete_chat`,
     `drop_unfollowed_empty_channels` and the unlink wipe leave none behind.
2. **The chat row carries the channel's facts** (`src/model.rs`):
   `pub struct ChannelInfo { pub followed: bool, pub followers: Option<u64>, pub verified: bool, pub invite_code:
   Option<String>, pub role: ChannelRole, pub active: bool, pub gap: Option<ChannelGap> }`, `pub struct ChannelGap
   { pub before: u64, pub floor_s: i64 }`, `pub enum ChannelRole { Follower, Admin, Creator }` (all `Clone, Debug,
   PartialEq, Eq`), and `Chat` gains `pub channel: Option<ChannelInfo>`: `None` for other chats and for a channel
   with no `channel_details` row. `CHAT_COLUMNS` gains one last column (index 28 at f3e6f0b; the last index after rebasing on items 13 to 23), `(SELECT
   json_object('followed', d.followed, 'followers', d.followers, 'verified', d.verified, 'invite', d.invite_code,
   'role', d.role, 'active', d.active, 'gap_before', d.gap_before, 'gap_floor', d.gap_floor) FROM channel_details d
   WHERE d.chat = c.id)`. `chat_from_row` (archive.rs 350) reads it as `Option<String>` and parses it with
   `serde_json` into a private `#[derive(Deserialize)] struct ChannelRow { followed: i64, followers: Option<i64>,
   verified: i64, invite: Option<String>, role: String, active: i64, gap_before: Option<i64>, gap_floor:
   Option<i64> }`: integers other than 0 are true, a negative count is `None`, a role other than `admin` or
   `creator` is `Follower`, and the gap is `Some` only when both gap fields are. A parse error logs
   `log::warn!("channel details unreadable")` and gives `None`. Every other `Chat { .. }` literal the compiler names
   (tests, `src/demo.rs`) gets `channel: None`.
3. **Details and followed from each list** (worker.rs 4450-4477 and `channels.rs`): the list task also sends
   `Command::ChannelsListed { generation, channels: Vec<ListedChannel> }`, before `ChannelNames`, with
   `ListedChannel { id, name, followers: Option<u64> (None for 0), verified: verification == Verified,
   invite_code, role (Owner → Creator, Admin → Admin, else Follower), active: state == Active }`. Its arm, with a
   matching generation, calls `set_channels_listed` and `emit_chat` for each chat it returns. A failed list changes
   nothing (the stored rows stand). `drop_unfollowed_empty_channels` stays; it runs after this arm, so it removes
   an unfollowed empty channel together with its new row.
4. **Pages** (`channels.rs`):
   - **Types** (`src/backend.rs`): `pub enum PageFailure { Offline, Failed }`, `pub struct PageSummary { pub added:
     u32, pub reached: bool, pub end: bool, pub oldest: Option<u64>, pub gap: Option<ChannelGap> }` (`Clone, Debug,
     PartialEq, Eq`); `Event::ChannelPage { chat, request: u64, messages: Vec<Message>, result: Result<PageSummary, PageFailure> }`
     (`messages` empty on a failure).
   - **The connection generation:** a new worker field `channel_connection: u64`, counted up in the `Connected`
     arm and wherever the worker drops its client (stop, disconnect, unlink). The same places clear `live_posts`
     (requirement 5). Each spawned task below carries the value it started with. A stale `ChannelPageFetched`
     gives `Err(Failed)` and stores nothing; a stale `ChannelWatchStarted` is ignored (the next `Connected`
     renews). `ChannelLeft` carries none: the server may have carried the leave out, so its answer is applied
     whenever it comes. `ChannelMuteSettled` uses its own per-command generation (requirement 6).
   - **Commands:** `Command::FetchChannelPage { chat: ChatId, before: Option<u64>, request: u64 }` and the internal
     `Command::ChannelPageFetched { chat, before, request, generation, result: Result<Vec<NewsletterMessage>, ()> }`.
   - With no client or no jid: `ChannelPage { result: Err(Offline) }` at once. Otherwise a spawned task calls
     `get_messages(jid, CHANNEL_PAGE = 20, before)` inside `tokio::time::timeout(30 s)` and sends
     `ChannelPageFetched` with `channel_connection`; an error or the timeout is `Err(())` and logs
     `log::debug!("channel page not fetched")` (no id, no error text). A stale answer gives `Err(Failed)`.
   - **Which kind of page:** `before == None` is the **newest** page. `before == Some(b)` with the chat's stored gap
     `Some(g)` and `g.before == b` is a **gap** page. Any other `before` is an **older** page.
   - **The arm,** before the loop: `newest_before = newest_channel_time(chat, &live_posts[chat])` for a newest page,
     `g.floor_s` for a gap page; then it sets the page guard (below). For each post, oldest first:
     - **Matched:** `channel_post_by_server(chat, server_id)`, else the post's `message_id` when `archive.message(chat,
       id)` finds a row. A matched post is `put_channel_post`ed and counts as already stored. A match with a post in
       `live_posts` (filed live since this connection began) counts as stored but not as matched for `reached`,
       because the posts missed offline lie below it.
     - **Removed** (`edit` 7 or 8): a matched post goes through `revoke_here` (worker.rs 2315; it writes the archive
       and emits nothing; its `bool` is ignored) and its id is added to the guard's `filed`; an unmatched one is
       skipped.
     - **Edited** (`edit` 3): the post's content is `message`, unwrapped from a `protocolMessage` of type
       `MESSAGE_EDIT` to its `edited_message` when it is one. A matched post is classified with the live path's
       content classifier and written with `archive.set_edited_content` (edited set to 1, time unchanged; `mentions` taken from the
       edited content's context info as the live edit path takes them), its id
       added to `filed`; an unmatched one is stored as a new post (next line) and then gets
       `set_edited_content` the same way.
     - **New** with `message: Some(m)`: `self.ingest(&Arc::new(m), &info)` with `info = MessageInfo { id:
       message_id, else "nl-{server_id}"; timestamp: DateTime::<Utc>::from_timestamp(
       original_timestamp.unwrap_or(timestamp) as i64, 0)` (an out-of-range value skips the post);
       `newsletter_server_id: Some(server_id)`; `source: MessageSource { chat: jid, sender: jid, is_from_me:
       is_sender, ..Default::default() }`, `..Default::default() }`. Both structs derive `Default` (wacore
       message.rs 182 and 417). The guard sees what `archive_message` files; a body that `ingest` takes down its
       protocol branch never reaches it, which is why edits are handled above.
     - Then `set_channel_counts` with the post's `views_count`, `reactions` and `votes`.
   - **The page guard,** a worker field `channel_page: Option<PageGuard { chat, kind, filed: Vec<String> }>`, read in
     `archive_message` for that chat only: it pushes the id to `filed` in place of emitting `Messages`,
     `ChatUpdated` and `Incoming`, and never unarchives. Unread: an older page's posts are never unread; a newest or
     gap page's posts follow the existing `read_through` rule alone (spec "Words used here": a post newer than the
     read mark is unread, however it arrived).
   - **Reached, and the gap,** after the loop. The chat keeps at most one gap. For a newest page, `reached` = any
     post matched (live matches aside), or the page's oldest time ≤ `newest_before`, or `newest_before` is `None`,
     or `end` (fewer than 20 posts); not `reached` → `set_channel_gap(chat, Some((oldest, floor)))`, where `floor`
     is the open gap's `floor_s` when one is open (the two holes join into one) and `newest_before` otherwise;
     reached → the gap is left as it is. For a gap page, `reached` = the page's oldest time ≤ `g.floor_s`, or `end`;
     a match does not count, because the posts between two joined holes are stored and would close the gap early.
     Reached → `set_channel_gap(chat, None)`; not reached → `Some((oldest, g.floor_s))`. An older page changes no
     gap, and its `reached` is reported as computed against nothing (always `true`; Kotlin does not read it).
   - Then the guard is taken and the arm emits, in order: `ChannelCounts` for the page's posts; `emit_chat(chat)`
     (its `channel.gap` is current); `ChannelPage { chat, request, messages: the rows of `filed`, oldest first, read
     back with `archive.message`, result: Ok(PageSummary { added: posts newly stored, reached, end, oldest: the
     page's lowest server id, gap: the chat's gap after this page }) }`. The page's posts travel only in
     `ChannelPage`, never as `Messages`, so the app can tell them from live posts with no ordering rule. Desktop
     never fetches pages, so it misses nothing.
5. **Live posts and counts** (`ingest`, `channels.rs`):
   - In `ingest`, a newsletter chat with `newsletter_server_id: Some(n)` calls `put_channel_post(chat, n, id)` after
     the message is filed. Outside a page guard it also adds `id` to the worker field `live_posts: HashMap<ChatId,
     HashSet<String>>`, cleared with each new `channel_connection` (the page arm's `newest_before` and matches
     leave these out).
   - `wa_events::Event::NewsletterLiveUpdate`, a new arm in `handle_wa_event` (worker.rs 4306): for each entry,
     `channel_post_by_server`; a known post gets `set_channel_counts(.., views: the stored value, reactions,
     votes)`; one `ChannelCounts` for the changed ones. Unknown server ids are ignored. Pushes that arrive after a
     feed stopped watching are applied all the same.
   - `Command::WatchChannel { chat, watch: bool }`: keeps `watched: HashMap<ChatId, Instant /* renew at */>`. `true`
     emits `ChannelCounts` with every stored post of the chat (from `channel_counts`, so the feed has counts and
     server ids offline), then, when connected, spawns `subscribe_live_updates` (inside `timeout(30 s)`), which
     sends the internal `Command::ChannelWatchStarted { chat, generation, seconds: Option<u64> }`; its arm stores
     `renew at = now + max(seconds - 30, 60) s` (`None`: now + 60 s) while the chat is still watched. The worker's
     5-second tick (the interval at worker.rs 1233, its arm at 1315) calls a new `renew_channel_watches()` that
     renews each watched chat that is due and connected; each `Connected` renews every watched chat. `false`
     removes it; nothing is sent to WhatsApp (the subscription runs out by itself).
   - `Event::ChannelCounts { chat, counts: Vec<PostCounts> }`, `pub struct PostCounts { pub id: String, pub
     server_id: u64, pub views: Option<u64>, pub reactions: Vec<(String, u64)>, pub votes: Vec<([u8; 32], u64)> }`
     (`Clone, Debug, PartialEq, Eq`).
6. **Mute and leave answers** (`src/backend.rs`, `src/backend/worker.rs`, `channels.rs`):
   - **Types:** `pub enum ChannelFailure { Offline, Refused }` (`Clone, Copy, Debug, PartialEq, Eq`), used by both
     answers below.
   - **Mute:** `Event::ChannelMuteFinished { chat, muted: bool, failure: Option<ChannelFailure> }`. A worker field
     `channel_mutes: HashMap<ChatId, PendingMute { generation: u64, previous: Option<i64> }>` (the mute's end in
     seconds before this command; `generation` counts up per command). `SetMuted` for a channel:
     - with no client, today's archive change stays (desktop's behaviour, spec "ZapFast desktop") and `Offline` is
       emitted;
     - otherwise, after today's archive change and `emit_chat`, `PendingMute` is stored and a spawned task runs,
       inside one `timeout(25 s)`: `set_admin_mute(muted)`; on success the chat-settings mute; if that fails,
       `set_admin_mute(!muted)` (its own error only logged). It sends `Command::ChannelMuteSettled { chat,
       generation, ok: bool }`; any failure or the timeout is `ok: false`.
     - The arm, only when `generation` is the chat's newest: `ok: false` writes `previous` back to the archive,
       `emit_chat`, and emits `failure: Some(Refused)`; `ok: true` emits `failure: None`; both remove the entry. An
       older generation's answer emits nothing (the newer command answers).
     - Chats other than channels keep `tell_phone` as today.
   - **Leave:** `Event::LeaveFinished { chat, failure: Option<ChannelFailure> }`, for groups and channels; this item
     adds it, and item 22 (after this one in the build order) builds on it. For a group, today's awaited
     `leave_group` emits it after its own outcome (`Offline` in the no-client branch, `Refused` after today's
     `Error`, `None` after `finish_leave`). For a channel, `leave_group` no longer awaits: with no client it emits
     today's `Error` and `Offline`; otherwise it spawns a task that runs `leave` inside `timeout(30 s)` and, on an
     error or the timeout, one `list_subscribed` inside its own `timeout(30 s)`, and sends `Command::ChannelLeft {
     chat, outcome: Left | NotListed | StillListed | CheckFailed }`. The arm: `Left` or `NotListed` →
     `finish_leave`, `set_channel_followed(chat, false)`, `emit_chat`, `failure: None` (spec review point 6);
     `StillListed` or `CheckFailed` → today's `Error`, `emit_chat`, `Refused`. The worker never waits on it; the
     longest a leave takes is 60 s.
7. **Media:** no change is planned. The build reads the library's download path for a key-less channel attachment
   (`fetch_attachment`, worker.rs 379, and the library's plain-text branch) and records in `build.md` whether it
   checks the file's `file_sha256`. If it does not, the fix goes in this pull request: a hash check after the
   plain-text download, with a unit test of that check function alone (good and wrong hash). Part 2's hands-on run
   opens an image post (spec "Media").
8. **ZapFast desktop:** `src/app.rs`'s `apply_backend_event` (3716) ends in `_ => {}`, so the new events need no
   arm there; any other exhaustive match the compiler names gets arms that ignore them. Desktop never sends the new
   commands.
9. **Tests** (the test modules of `src/backend/worker/channels.rs` and `src/archive/channels.rs`), all driving
   commands and internal commands on a worker with an unconnected client and a fresh archive:
   - archive: `listed_channels_keep_details_and_followed`, `listing_creates_a_row_for_a_channel_with_no_post`,
     `unlisted_channel_is_unfollowed_after_restart` (a new archive handle on the same file keeps `followed = 0`),
     `relisted_channel_loses_its_left_mark`, `zero_followers_is_none`, `chat_row_reads_channel_details`
     (integers as booleans, an unknown role, a half gap), `purging_a_chat_removes_its_channel_rows`;
   - list arm: `failed_list_changes_nothing`, `listed_arm_emits_changed_chats`;
   - pages through `ChannelPageFetched`: `page_stores_new_posts_with_server_ids`,
     `page_matches_by_server_id_and_by_message_id`, `page_applies_edits_and_keeps_edited`,
     `page_applies_removals`, `page_keeps_first_posted_time`, `older_page_is_never_unread`,
     `newest_page_follows_the_read_mark`, `page_never_notifies`, `newest_page_short_of_the_stored_opens_a_gap`,
     `gap_pages_close_the_gap_when_they_reach_the_floor` (three pages, the gap open after the first two),
     `catching_up_then_opening_keeps_the_gap`, `live_post_then_newest_page_keeps_the_hole`,
     `second_hole_joins_the_open_gap`, `gap_page_matches_do_not_close_it`, `page_posts_travel_in_the_answer`,
     `older_page_changes_no_gap`, `stale_connection_page_fails`, `late_leave_answer_is_applied`,
     `page_without_a_connection_is_offline`;
   - live and watch: `live_post_keeps_its_server_id` (`ingest` with `newsletter_server_id`),
     `live_update_changes_counts`, `watch_sends_stored_counts`, `watch_started_sets_renewal_and_stop_clears_it`;
   - read: `channel_read_sends_no_receipts` (`MarkRead { receipts: false }` on a channel: read position moved, sync
     queued, no receipt ids);
   - mute through `ChannelMuteSettled`: `channel_mute_reports_success`,
     `channel_mute_refused_puts_the_archive_back`, `superseded_mute_answer_is_silent`, `channel_mute_offline_reports`;
   - leave through `ChannelLeft`: `leave_left_and_not_listed_unfollow`, `leave_still_listed_is_refused`,
     `leave_offline_reports`, `group_leave_reports_finished`;
   - `deleting_a_post_removes_its_counts`.

Nothing else in the core changes. Existing commands this item uses: `OpenChat` and `LoadOlder` (the archive's pages,
which a channel uses like any chat), `MarkRead`, `SetMuted`, `LeaveGroup { chat, archive }`, `FetchAvatar`,
`Download`, `CancelDownload`.

### Bridge contract (`rust/zapfast-ffi/src/`)

- **`api.rs`, commands** (each `Debug` arm prints the variant name and only the flags shown; never an id):
  - `MarkChannelRead { chat: String }` → `Command::MarkRead { chat, receipts: false }`;
  - `FetchChannelPage { chat: String, before: Option<u64>, request: u64 }` → the core's; Debug
    `FetchChannelPage(newest)` or `FetchChannelPage(before)`;
  - `WatchChannel { chat: String, watch: bool }`; Debug `WatchChannel(true)` or `(false)`;
  - `LeaveGroup { chat: String, archive: bool }` → `Command::LeaveGroup`; this item adds it (item 22, later in the
    build order, uses it). This plan always sends `archive: false`.
- **`api.rs`, records:**
  - `FfiChannel { id: String, name: String, last_activity_ms: i64, unread: u32, marked_unread: bool, muted: bool,
    last: Option<FfiLastMessage>, details: Option<FfiChannelDetails> }`; `muted` is `muted_until.is_some()` at the
    time of mapping (a channel mute has no end).
  - `FfiChannelDetails { followers: Option<u64>, verified: bool, invite_code: Option<String>, role: FfiChannelRole,
    active: bool, gap: Option<FfiChannelGap> }`, `FfiChannelGap { before: u64, floor_ms: i64 }` (the core's
    seconds × 1000), `enum FfiChannelRole { Follower, Admin, Creator }`.
  - `FfiPostCounts { message_id: String, server_id: u64, views: Option<u64>, reactions: Vec<FfiReactionCount>,
    votes: Vec<FfiVoteCount> }`, `FfiReactionCount { emoji: String, count: u64 }`, `FfiVoteCount { option_hash:
    String /* 64 lower-case hex */, count: u64 }`.
  - `FfiPageSummary { added: u32, reached: bool, end: bool, oldest: Option<u64>, gap: Option<FfiChannelGap> }`,
    `enum FfiPageFailure { Offline, Failed }`, `enum FfiChannelFailure { Offline, Refused }`. The core's
    `ChannelFailure` maps variant for variant to `FfiChannelFailure`, and that to Kotlin's `ChannelFailure`
    (`Offline` → `NotConnected`, `Refused` → `Refused`).
  - Records derive `uniffi::Record, Clone, PartialEq, Eq`, enums `uniffi::Enum, Clone, Copy, Debug, PartialEq, Eq`,
    as `FfiEvent` derives `PartialEq, Eq`. `FfiChannel`, `FfiChannelDetails`, `FfiChannelGap`, `FfiPostCounts`,
    `FfiReactionCount`, `FfiVoteCount` and `FfiPageSummary` join `redacted_debug!`.
- **`api.rs`, events**, each with an arm in `FfiEvent`'s hand-written `Debug`:
  - `Channels { channels: Vec<FfiChannel> }` (Debug: the count), `ChannelUpdated { channel: FfiChannel }`,
    `ChannelRemoved { id: String }` (Debug: variant only);
  - `ChannelPosts { channel: String, posts: Vec<FfiMessage>, older: bool, complete: bool }`, `ChannelPostUpdated {
    post: FfiMessage }`, `ChannelPostRemoved { channel: String, id: String }` (Debug: counts and flags);
  - `ChannelCounts { channel: String, counts: Vec<FfiPostCounts> }` (Debug: the number of posts);
  - `ChannelPage { channel: String, request: u64, posts: Vec<FfiMessage>, summary: Option<FfiPageSummary>,
    failure: Option<FfiPageFailure> }` (exactly one of the last two is set; Debug: the request, the number of posts,
    `added`, the flags or the failure);
  - `ChannelMuteFinished { channel: String, muted: bool, failure: Option<FfiChannelFailure> }`;
  - `LeaveFinished { chat: String, failure: Option<FfiChannelFailure> }`.
- **`chats.rs`, channels:** `pub(crate) fn followed(chat: &Chat) -> bool`: `chat.is_channel() && !chat.left &&
  chat.channel.as_ref().is_none_or(|info| info.followed)`; `channel(chat: Chat) -> FfiChannel`, filling `last` with
  the existing `last_message`.
- **`map.rs`, the split filter:** `shown()` (541) stays for message, removal, clear, draft and outbox events (chats
  only). A new `media_shown(chat)` (not status) is used for `DownloadProgress`, `Media` (which gives `Downloaded`)
  and `ChatMedia`, so a channel's downloads reach the media repository, which is keyed by chat already.
- **`map.rs`, events.** This builds on item 17's `map::events(event, &mut listing)` (plan 032), which is merged
  first:
  - `Event::Chats(list)` and `BlocklistMapped { chats, .. }` → item 17's events, then `Channels` with every
    `followed` chat in the list. `ChatUpdated(chat)` for a channel → `ChannelUpdated` when `followed`, else
    `ChannelRemoved`; `ChatRemoved { chat }` for a channel id → `ChannelRemoved`.
  - `Messages` for a channel → `ChannelPosts`; `MessageUpdated` → `ChannelPostUpdated`; `MessageDeleted` →
    `ChannelPostRemoved`; `Incoming` for a channel → nothing (channels never notify).
  - `ChannelCounts`, `ChannelPage`, `ChannelMuteFinished`, `LeaveFinished` → their events, hashes as hex, a gap's
    floor × 1000.
  - `Event::Error("Could not leave the channel.")` → nothing (`LeaveFinished` says it). The group text stays.
  - `exposed` adds `FetchChannelPage`, `WatchChannel` and `LeaveGroup`; `ChannelsListed`, `ChannelPageFetched`,
    `ChannelWatchStarted`, `ChannelMuteSettled` and `ChannelLeft` stay unexposed. Its doc list names change 039.
- **Tests (`tests.rs`):** `channel_commands_are_exposed_and_map` (incl. `MarkChannelRead` → `receipts: false`);
  `channels_cross_on_their_own_event` (a full list with chats and channels gives the chat events without channels
  and `Channels` with only followed ones; no details yet counts as followed; left or unfollowed does not);
  `channel_update_and_removal_map`; `channel_posts_never_reach_chats` (`Messages`, `MessageUpdated`,
  `MessageDeleted`, `Incoming`); `channel_media_events_cross`; `counts_page_mute_and_leave_map` (incl. counts in the
  millions, hex hashes and a gap in ms); `leave_error_text_is_not_passed_on`; `debug_hides_channel_fields` (every
  new command, event and record: no id, name, invite code, text or count). Existing tests that build `Chat` get
  `channel: None`.

### The model types (`:core:model`)

`android/core/model/src/main/kotlin/com/xenostar/zapfast/core/model/Channels.kt`, new. Every `toString` hides ids,
names, links, invite codes, texts and counts:

```kotlin
data class ChannelSummary(
    val id: ChatId, val name: String, val lastActivityMs: Long, val unread: Int, val markedUnread: Boolean,
    val muted: Boolean, val last: LastMessage?, val details: ChannelDetails?,
) { val hasUnread: Boolean get() = unread > 0 || markedUnread } // "ChannelSummary(unread=…, muted=…)"
data class ChannelGap(val before: Long, val floorMs: Long)
data class ChannelDetails(
    val followers: Long?, val verified: Boolean, val inviteCode: String?, val role: ChannelRole, val active: Boolean,
    val gap: ChannelGap?,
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
    data class Added(val added: Int, val reached: Boolean, val end: Boolean, val oldest: Long?, val gap: ChannelGap?) :
        PageOutcome
    data object NotConnected : PageOutcome
    data object Failed : PageOutcome
}
data class ChannelPageAnswer(
    val channel: ChatId, val request: Long, val posts: List<ChatMessage>, val outcome: PageOutcome,
)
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
sealed interface MuteAllOutcome {
    data object NotConnected : MuteAllOutcome
    data class Done(val changed: Int, val failed: Int) : MuteAllOutcome // failed > 0 shows "Couldn't change n channels"
}
enum class UnfollowResult { Unfollowed, NotConnected, Failed }
```

`unread` mirrors `FfiChannel.unread` saturated to `Int`; `followers`, `views`, counts and server ids map `u64` to
`Long` with `coerceAtMost(Long.MAX_VALUE)`.

**Connected,** wherever this plan says it: `bridge.state.value.link is LinkStatus.Connected` (CoreState.kt 26).

### Bridge flows (`CoreBridge`, `RealCoreBridge`)

- **`channels: StateFlow<Map<ChatId, ChannelSummary>?>`**: null until the first `Channels`; `Channels` replaces it,
  `ChannelUpdated` puts, `ChannelRemoved` removes; reset to null where `chats` resets (stop, unlink, logged out).
- **`channelFeed: SharedFlow<ConversationEvent>`**: `ChannelPosts` → `ConversationEvent.Page`, `ChannelPostUpdated`
  → `Updated`, `ChannelPostRemoved` → `Removed`, the messages through the conversation's `FfiMessage.toModel()`
  (ConversationMappers.kt 72). `FfiEvent.Downloaded` for a chat whose id ends in `@newsletter` goes to `media` as
  today and, as `FileSaved` (ConversationMappers.kt 68), to `channelFeed` instead of `conversation`
  (RealCoreBridge.kt 244), so feed posts get their local files.
- **`channelCounts: SharedFlow<ChannelCountsEvent>`, `channelPages: SharedFlow<ChannelPageAnswer>`,
  `channelMutes: SharedFlow<ChannelMuteAnswer>`, `leaves: SharedFlow<LeaveAnswer>`**: not replayed,
  `extraBufferCapacity = CONVERSATION_BUFFER`, `SUSPEND`, emitted with `runBlocking { emit }` on the event thread as
  `conversation` is. Every caller that waits for an answer collects with `onSubscription` before it sends.
- **`FakeCoreBridge`** (`:core:testing`) gets each as a `MutableStateFlow` or `MutableSharedFlow` and records sent
  commands as today; `FakeChannels` builders give the fake core's cases (spec "Bridge"): no older posts, a gap,
  failure, not connected, a refused mute, a refused unfollow, a channel you run, no link, counts in the millions.

### Plain functions (`ChannelRules.kt`, `ShortCount.kt`, no Android types but ICU)

In `android/core/data/src/main/kotlin/com/xenostar/zapfast/core/data/channels/`:

- `order(channels: Collection<ChannelSummary>): List<ChannelSummary>`: with a post (`last != null`) by
  `lastActivityMs` descending, ties by `id.value`; then those with no post by name (`Collator` for `Locale.ROOT`,
  then id).
- `filter(list, filter)`: `Unread` keeps `hasUnread`; `Muted` keeps `muted`.
- `search(list, query)`: blank keeps all; else `ChatSearch.matches(displayName(it), query)`.
- `displayName(c) = c.name.ifBlank { "Channel" }` (the string resource in part 2 passes the word in).
- `navDot(channels: Map<ChatId, ChannelSummary>?) = channels.orEmpty().values.any { it.hasUnread && !it.muted }`.
- `topReactions(counts: List<ReactionCount>): List<ReactionCount>`: count descending, stable (server order on ties),
  first 3. A removed post gets none (part 2 checks the content).
- `followerLine(details)`: null when `details == null` or `followers == null`.
- `ShortCount.kt`: `fun shortCount(n: Long, locale: Locale): String =
  NumberFormatter.withLocale(locale).notation(Notation.compactShort()).precision(Precision.maxFraction(1)
  .withMaxDigits(3)).roundingMode(RoundingMode.DOWN).format(n).toString()` (`android.icu.number`, API 30+; the app's
  minimum is 31), so 12,480 gives "12.4K", 99,999 "99.9K", 999,999 "999K", 1,250,000 "1.2M" (spec "A short count").
  `fullCount(n, locale)` with `NumberFormat.getIntegerInstance(locale)` for TalkBack. Its tests run on Robolectric
  (ICU is there).
- `const val CATCH_UP_AFTER_CONNECT: Boolean` (set from step 0), `GAP_PAGES = 10`, `EMPTY_OLDER_PAGES = 5`,
  `MUTE_ALL_PACE_MS = 500L`, `MUTE_ANSWER_LIMIT_MS = 35_000L`, `CATCH_UP_PACE_MS = 2_000L`.

### Updates (`ChannelRepository.kt`)

`interface ChannelRepository`, `@Singleton class DefaultChannelRepository @Inject constructor(bridge: CoreBridge,
@ApplicationScope scope: CoroutineScope, @ChannelDispatcher dispatcher: CoroutineDispatcher)`; its state is touched
only on `dispatcher` (`Dispatchers.Default.limitedParallelism(1)`), bound with `@Binds` in `DataModule` as the
other repositories are.

- **`val channels: StateFlow<List<ChannelSummary>?>`**: `bridge.channels` with the pending mutes laid over, through
  `order`; null until the first list. **`val navDot: StateFlow<Boolean>`**.
- **`suspend fun mute(id, muted): MuteResult`:** not connected → `NotConnected`, nothing sent. While a mute of the
  same channel waits, a second call returns the waiting call's result (one `Deferred` per channel). Else the
  overlay `pending[id] = muted` at once, then `bridge.send(SetMuted(id, if (muted) 0L else null))`, collecting
  `channelMutes` for `id` with that `muted` from before the send. The answer clears the overlay:
  - `failure == null` → `Changed`;
  - `Refused` → `Failed` (the core already put the archive back);
  - `NotConnected` (the core lost its client between the check and the command, and kept the archive change, as on
    desktop) → the repository sends `SetMuted` with the previous value at once, so nothing changes (spec "not
    connected"), and returns `NotConnected`.
  No answer in `MUTE_ANSWER_LIMIT_MS` (35 s; the core's own limit is 25 s) → overlay cleared, `Failed`.
- **`suspend fun muteAll(muted): MuteAllOutcome`:** not connected → `MuteAllOutcome.NotConnected`. Else the followed
  channels whose `muted != muted`; every target's overlay is set at once; the `SetMuted` commands go one at a time,
  each waiting for its answer as `mute` does (same limit), the next sent after that answer or `MUTE_ALL_PACE_MS`
  after the previous send, whichever is later, so 40 channels take at least 20 s. Each answer clears its overlay;
  the result is `Done(changed, failed)` for the one snackbar. When the link stops being connected mid-run, the
  rest count as failed with their overlays cleared. A single `mute` during a run waits on the run's `Deferred` for
  that channel when one exists.
- **`suspend fun unfollow(id): UnfollowResult`:** not connected → `NotConnected`; a channel whose role is `Creator`
  → `Failed` (part 2 never offers it). Else `bridge.send(LeaveGroup(id, archive = false))`, collecting `leaves` for
  `id` from before the send, with no timer of its own (the core always answers, within 60 s): `failure == null` →
  `Unfollowed` (the core has already sent `ChannelRemoved`); `NotConnected` → `NotConnected`; `Refused` → `Failed`.
- **`fun channel(id): ChannelSummary?`** for the feed's top bar: `bridge.channels.value?.get(id)`.

### The feed (`ChannelFeedRepository.kt`, `ChannelFeedStore.kt`)

`interface ChannelFeedRepository { fun feed(id): StateFlow<ChannelFeed>; fun open(id); fun close(id); fun
loadOlder(id); fun retry(id); fun isOpen(id): Boolean }`, `@Singleton class DefaultChannelFeedRepository @Inject constructor(bridge,
@ApplicationScope scope, @ChannelDispatcher dispatcher, requests: RequestIds)`; per open channel a
`ChannelFeedStore` that wraps item 9's `ConversationStore` (its `Page`, `Updated`, `Removed`, `FileSaved` merging by
id and time) and adds `counts: Map<String, PostCounts>`, `serverIds: Map<String, Long>`, `first`, `top`,
`heldBack: List<ChatMessage>`, `gapPages`, `emptyOlder` and `floorMs: Long?`. Reference-counted like
`DefaultConversationRepository` (rotation keeps one open). The channel's details are read from
`bridge.channels.value?.get(id)?.details`.

- **What is shown.** `posts` is the store's merged posts with two rules while a gap is open (`floorMs != null`,
  from `details.gap` or a page answer's `gap`):
  - posts the gap pages bring (their answers' `posts`) are kept in `heldBack` and not shown until the gap closes or `GAP_PAGES` pages have
    been fetched this visit; then they are merged in;
  - after those `GAP_PAGES` pages with the gap still open, stored posts with `timeMs <= floorMs` are hidden until
    the gap closes, so posts on either side of a hole are never shown together. This hides posts already on screen
    only when more than 200 posts were missed (owner's answer to question 2).
- **`open(id)`, first reference:** `unreadAtOpen = bridge.channels.value?.get(id)?.unread ?: 0`; sends `OpenChat(id)`
  (the archive's newest page), `WatchChannel(id, true)` and `MarkChannelRead(id)`. The archive page shows at once:
  posts → `first = Shown`, `unreadFrom = ConversationStore.unreadStart(posts, unreadAtOpen)` once (spec
  "Opening"). Then:
  - **suspended** (`details?.active == false`): `top = End`, no `FetchChannelPage`; with nothing stored `first =
    NoPosts` (AC-20);
  - **connected:** `FetchChannelPage(id, null, request)` (the newest page) first, always, so posts newer than a
    stored gap are fetched even when catching up skipped the channel; its answer's `gap` (a stored one, joined with
    any new hole) then starts the gap pages. With nothing stored, `first = Loading` until it answers;
  - **not connected:** with nothing stored, `first = NotConnected`.
- **A newest or gap page's answer, `Added`:** the page's posts come in the answer's `posts`. A newest page's
  posts merge into the store; a gap page's go to `heldBack` (below). Posts → `first = Shown`; nothing stored and `added == 0 && end` → `NoPosts`. `added > 0` while the feed is open → `MarkChannelRead`
  (so posts that arrive while the feed is on screen are read at once, spec "Read state"). The answer's `gap` sets
  `floorMs`; a gap still open and fewer than `GAP_PAGES` gap pages this visit → the next gap page,
  `FetchChannelPage(id, gap.before, request)`, at once; `gap == null` → `heldBack` merged, nothing hidden.
  `Failed` → `first = Failed` when nothing is shown, else `top = Failed`. `NotConnected` → as not connected at open.
- **`loadOlder(id)`** (part 2 calls it within a screen of the oldest shown post): ignored while `top` is `Loading`
  or `End`. In order:
  1. a gap still open → the next gap page (past `GAP_PAGES`, one per call);
  2. else the archive is not complete (`ConversationStore`'s flag) → `LoadOlder(chat, oldest's time, oldest's id)`,
     offline too;
  3. else connected → `top = Loading` and `FetchChannelPage(id, before = the lowest server id in serverIds,
     request)` (an older page); with no stored server id, `before = null` and the answer is handled as a newest page;
  4. else `top = NotConnected`; the repository sends the step again on the next move to connected while the feed is
     open with `top == NotConnected`.
  After a server page, `ConversationStore` marks the archive incomplete (ConversationStore.kt 134), so the next call
  reads the archive first, which now holds the page; this alternation is intended.
- **An older page's answer:** its `posts` merge into the store; `end` → `top = End` (no more asks this visit); `added == 0 && !end` → the next older
  page at once, up to `EMPTY_OLDER_PAGES` (5) in a row, then `Idle`; `added > 0` → `Idle`; `Failed` → `Failed`.
- **`retry(id)`:** `first == Failed` → the newest page again; `top == Failed` → `loadOlder` again.
- **Live:** `channelFeed` events for an open channel go to its store; `channelCounts` merge into `counts` and
  `serverIds`. A `Page(older = false)` on `channelFeed` after the archive's first page has arrived is a live post
  (pages from the server never come this way): `MarkChannelRead(id)`, at most once a second.
- **`close(id)`, last reference:** `WatchChannel(id, false)`; the store is dropped after 30 s (process death and
  rotation keep the scroll in part 2's saved state, not here).
- Answers are matched by `request` (`RequestIds`, an `AtomicLong` counter); an answer for a request this store did
  not send is ignored.

### Catching up (`ChannelCatchUp.kt`)

`@Singleton class ChannelCatchUp @Inject constructor(bridge, @ApplicationScope scope, @ChannelDispatcher
dispatcher, requests: RequestIds, feeds: ChannelFeedRepository)`, started by the application in part 2. With
`CATCH_UP_AFTER_CONNECT` false, `start()` returns at once.

- On each move to connected: waits for the next `bridge.channels` change or 10 s, then for each followed channel in
  `order`, skipping a suspended one and one whose feed is open (`feeds` exposes `isOpen(id)`), sends
  `FetchChannelPage(id, null, request)`, collecting `channelPages` for that request from before the send, waits for
  its answer (60 s at most), then `CATCH_UP_PACE_MS`, then the next. A disconnect ends the round; a new connection
  starts a new one.
- It fetches only the newest page. When that page does not reach the stored posts, the core stores the gap
  (`channel_details.gap_*`), and the feed continues it when opened, so no hole is left behind.
- 40 channels take about 1.5 minutes. The page's posts newer than the read mark are unread, so the rows and the nav
  dot catch up.

### Logging

`toString`s of every new type hide what PRD F-SEC-8 lists; the repositories log only counts and outcomes
(`"channel page added=3 end=false"`, `"mute all changed=12 failed=1"`). A test per type checks its `toString`.

### Files that change

Fork (`Mrunal-Shah7/zapfast`, `android-core`):

| File | Change |
|---|---|
| `src/archive/channels.rs` | Create: the schema and archive functions of requirement 1, its tests |
| `src/backend/worker/channels.rs` | Create: the arms, tasks and server functions of requirements 3 to 6, its tests |
| `src/archive.rs` | Modify: `mod channels`, its `SCHEMA` in `prepare`, the `CHAT_COLUMNS` column, `chat_from_row`, `purge_chat_rows` |
| `src/model.rs` | Modify: `ChannelInfo`, `ChannelGap`, `ChannelRole`, `Chat.channel` |
| `src/backend.rs` | Modify: the commands, internal commands, events and types of requirements 3 to 6 |
| `src/backend/worker.rs` | Modify: `mod channels`, the list task's `ChannelsListed`, the page guard in `archive_message`, `ingest`'s server id, the `handle_wa_event` arm, the tick's `renew_channel_watches`, `SetMuted` and `leave_group` for channels, the fields |
| `src/demo.rs`, test files the compiler names | Modify: `channel: None` |

This repository:

| File | Change |
|---|---|
| `core/zapfast` | Modify: the submodule pointer, once, to the fork pull request's merge |
| `rust/zapfast-ffi/src/api.rs`, `map.rs`, `chats.rs`, `tests.rs` | Modify: the contract above and its tests |
| `android/core/model/src/main/kotlin/com/xenostar/zapfast/core/model/Channels.kt` | Create |
| `android/core/model/src/test/kotlin/com/xenostar/zapfast/core/model/ChannelsTest.kt` | Create: `hasUnread`, `link`, `toString`s |
| `android/core/bridge/src/main/kotlin/com/xenostar/zapfast/core/bridge/ChannelMappers.kt` | Create: `FfiChannel`, `FfiPostCounts`, the page, mute and leave answers to model types |
| `android/core/bridge/src/main/kotlin/com/xenostar/zapfast/core/bridge/CoreBridge.kt`, `RealCoreBridge.kt` | Modify: the flows and the `Downloaded` routing |
| `android/core/bridge/src/test/kotlin/com/xenostar/zapfast/core/bridge/ChannelMappersTest.kt` | Create |
| `android/core/testing/src/main/kotlin/com/xenostar/zapfast/core/testing/FakeCoreBridge.kt` | Modify: the flows |
| `android/core/testing/src/main/kotlin/com/xenostar/zapfast/core/testing/FakeChannels.kt` | Create |
| `android/core/data/src/main/kotlin/com/xenostar/zapfast/core/data/channels/ChannelRules.kt`, `ShortCount.kt`, `ChannelRepository.kt`, `ChannelFeedRepository.kt`, `ChannelFeedStore.kt`, `ChannelCatchUp.kt`, `ChannelQualifiers.kt` | Create (`ChannelQualifiers.kt`: `@ChannelDispatcher`, `RequestIds`) |
| `android/core/data/src/main/kotlin/com/xenostar/zapfast/core/data/DataModule.kt` | Modify: the bindings and the dispatcher |
| `android/core/data/src/test/kotlin/com/xenostar/zapfast/core/data/channels/ChannelRulesTest.kt`, `ShortCountTest.kt`, `ChannelRepositoryTest.kt`, `ChannelFeedRepositoryTest.kt`, `ChannelCatchUpTest.kt` | Create |
| `TRD.md` §5.3, `docs/design/DESIGN.md` §11 | Modify: the words in "Concerns" (owner, 2026-12-24) |
| `docs/system-review/07-updates.md`, `10-platform.md` | Modify: the bridge contract and the new data layer |
| `docs/changes/039-updates-and-channels/build.md` | Create: step 0's result, the media finding, what was not checked |

The package paths follow the modules' existing ones; the builder checks each against the module before creating a
file. Migrations: the `CREATE … IF NOT EXISTS` statements of fork requirement 1 (an existing archive gets empty
tables; channels with no row count as followed until the next list) and the `chats` read's new column. Nothing in
the app's own stores.

### Order of work

1. **Step 0, the probe** (owner's session, the phone): records `CATCH_UP_AFTER_CONNECT`.
2. **The fork pull request** (`feature/channel-pages` in the fork), requirements 1 to 9 with their tests, in their
   numbered order; the fork's CI green; merged in the fork by the owner. It rebases on any fork pull request of items 13 to 23 merged before it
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
- **The shape of an edited page post** is not known from a real answer. The plan handles both a full message and a
  `MESSAGE_EDIT` protocol message; the build records which one WhatsApp sends in `build.md`.
- **Rate limits:** a feed opening sends 1 page (up to 11 with a gap, 6 more when older pages come back empty), each
  scroll up 1, the count watch about one a minute while the feed is on screen (the library notes a real session
  answered 90 s), catching up 1 per channel 2 s apart, "Mute all" 2 calls per channel 500 ms apart at the fastest.
  A refused request shows "Try again"; no request repeats by itself except the renewal and the steps above.
- **Server sequences without unit tests:** the mute pair with its put-back, leave with its check, and the watch call
  are tested only through their internal answers; part 2's hands-on run (AC-24) checks them on a channel the owner
  names.
- **Unfollow and mute are real** on the account: only the hands-on run of part 2 sends them, on a channel the owner
  names (AC-24); part 1's tests use the fake core and the worker's internal commands.
- **The leave check:** a channel the server still lists after a failed leave is `Refused`; if `list_subscribed`
  itself fails or runs out of time, `Refused` too, so a leave that did succeed may read as failed once; the next list
  removes it.
- **Hidden stored posts:** after 10 gap pages with the gap still open, stored posts below it hide until the gap
  closes. Only a channel with more than 200 missed posts reaches this.
- **Desktop:** the mute put-back and the offline `ChannelMuteFinished` (spec question 8) and, as the owner
  agreed in question 6, followed channels with no post in desktop's Channels filter are the desktop-visible changes. `channel_mute_refused_puts_the_archive_back` and `channel_mute_offline_reports` run in the core shared
  by both; the fork's CI checks that desktop compiles.

### Proof

| Criterion | Shown by |
|---|---|
| AC-1 (data) | `ChannelRulesTest.orderNewestFirstTiesByIdNoPostLast`, `.noNameIsChannel`; `ChannelRepositoryTest.emptyListAndRemovals`; fork `listed_channels_keep_details_and_followed`, `listing_creates_a_row_for_a_channel_with_no_post`, `unlisted_channel_is_unfollowed_after_restart`, `relisted_channel_loses_its_left_mark` |
| AC-2 (data) | `ChannelsTest.hasUnread`; screens in part 2 |
| AC-3, AC-4 (data) | `ChannelRulesTest.filters`, `.searchIsCaseAndAccentBlind`, `.searchIgnoresPosts` |
| AC-5 | `ChannelRepositoryTest.muteAllPacesAndCountsFailures`, `.muteAllNotConnected`, `.muteAllDisconnectMidRun`, `.refusedOneGoesBack` |
| AC-6 | `ChannelRulesTest.navDot` (unmuted unread, read, muted, muted while unread); `ChannelCatchUpTest.newerPostsLightTheDot`; fork `newest_page_follows_the_read_mark` |
| AC-7 | `ChannelFeedRepositoryTest.opensAtUnread`, `.firstLoadStates`, `.gapPagesHeldBackUntilClosed`, `.storedGapContinuesOnOpen`, `.pastTenGapPagesHidesBelowTheFloor`, `.overlapNeverTwice`; fork `page_matches_by_server_id_and_by_message_id`, `newest_page_short_of_the_stored_opens_a_gap`, `gap_pages_close_the_gap_when_they_reach_the_floor`, `catching_up_then_opening_keeps_the_gap` |
| AC-8 (data) | `ShortCountTest` (999, 1,000, 2,000, 12,480, 99,999, 100,000, 999,999, 1,250,000, in English and one other locale); `ChannelRulesTest.followerLine` (unknown, 0) |
| AC-9 (data) | fork `page_applies_edits_and_keeps_edited`, `page_applies_removals`, `page_keeps_first_posted_time` |
| AC-10, AC-11 (data) | `ChannelRulesTest.topReactions` (none, one, five with ties); `ChannelFeedRepositoryTest.countsMerge` |
| AC-13 | `ChannelFeedRepositoryTest.olderFromArchiveThenServer`, `.emptyOlderPagesContinue`, `.endStopsAsking`, `.failedThenRetry`, `.notConnectedThenConnected` |
| AC-14 | fork `older_page_is_never_unread`, `page_never_notifies`; `channel_posts_never_reach_chats` |
| AC-15 (data) | `ChannelFeedRepositoryTest.liveAndCounts`, `.closeStopsWatching`, `.channelFilesReachTheFeed`; fork `live_update_changes_counts`, `watch_started_sets_renewal_and_stop_clears_it` |
| AC-16 | `ChannelFeedRepositoryTest.openMarksRead`, `.pagePostsWhileOpenAreRead`, `.liveWhileOpenMarksRead`; fork `channel_read_sends_no_receipts` |
| AC-17 | `ChannelRepositoryTest.muteChangedNotConnectedFailedTimeout`, `.secondTapGetsTheFirstResult`, `.coreOfflinePutsTheMuteBack`; fork `channel_mute_refused_puts_the_archive_back`, `superseded_mute_answer_is_silent` |
| AC-19 (data) | `ChannelRepositoryTest.unfollowAgreedRefusedNotConnectedCreator`; fork `leave_left_and_not_listed_unfollow`, `leave_still_listed_is_refused` |
| AC-20 (data) | `ChannelsTest.roleAndActive`; `ChannelFeedRepositoryTest.suspendedFetchesNothing` |
| AC-21 | the bridge tests above |
| AC-22 | the fork's tests above; its CI |
| AC-25 (data) | `ChannelsTest.toStringsHideFields`, `debug_hides_channel_fields` |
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
- **Keeping the gap in the app only:** catching up would store a newest page that does not reach the stored posts,
  and the feed opened later would never know of the hole; the core keeps the gap with the channel.
- **A fake server inside the fork's tests:** the library's fakes are private to it; driving the internal answer
  commands tests the same arms without a second copy of the protocol.
- **An app timer for unfollow:** the core always answers; a timer could report a failure for a leave that worked
  (spec review point 6).

## Concerns

- **Fork pull request order:** items 13, 14, 16, 18, 19, 20 and 21 have agreed fork pull requests, and item 23's
  spec adds one, in `src/backend.rs`, `src/backend/worker.rs` and `src/model.rs`. They come before this item in the
  build order (row 24 follows row 23); this one rebases on whichever are merged, adding beside theirs. Item 17's
  `map::events(event, &mut listing)` is the signature the bridge part builds on. Items 22 and 25
  come after and rebase on this one. When two are built with no merge between them, the owner may move the pointer
  once for both, and says so under "Decided while building".
- **Item 22's leave answer:** item 22 (PR 99, after this item in the build order) asks for typed leave answers.
  This item adds `LeaveGroup` and `LeaveFinished` for groups and channels; item 22's plan builds on them and adds
  its group-only cases (Exit and delete).
- **The probe** needs a channel that posts during the hour ZapFast is stopped; if none does, the owner picks a busy
  channel to follow first, or the result is "not known" and the owner decides (question 3).
- **TRD §5.3**, "Channels" row, words the owner agreed (2026-12-24): "Channels | `ChannelsListed` (details and followed),
  `FetchChannelPage`, `WatchChannel`, `MarkRead { receipts: false }`, `SetMuted`, `LeaveGroup` (change 039) | chat
  rows with `channel`, `ChannelCounts`, `ChannelPage`, `ChannelMuteFinished`, `LeaveFinished`, channel messages on
  their own bridge events | F-UPD-*", with the [VERIFY@M0] tag removed.
- **DESIGN §11**, words the owner agreed (2026-12-24): Updates: "… channel rows (…) → empty state when no channel is
  followed (`campaign`, 'Follow channels from WhatsApp on your phone, and they show up here.') …"; Channel: "… feed
  bubbles at 90% width with a view count (`visibility`) on every post that has one …; in a channel you run the pill
  reads 'Post from WhatsApp on your phone'".

## Questions for the owner

Answered by the owner on 2026-12-24 (PR 111): yes to all five suggestions.

1. **EGM review of this plan:** run it before agreeing. **Answer: yes** (installed for this session only).
2. **Filling a gap:** up to 10 pages (200 posts) at opening, then by scrolling, with no gap ever shown. **Answer:
   yes.** After the EGM review the feed holds back the pages' posts rather than the stored ones until the gap
   closes, so posts on screen stay; stored posts below a gap hide only past 10 pages ("The feed").
3. **The probe for catching up:** step 0 runs in the owner's build session, before the fork pull request, and sets
   `CATCH_UP_AFTER_CONNECT`. **Answer: yes.**
4. **Pace:** "Mute all" one channel every 500 ms; catching up one channel every 2 s. **Answer: yes.**
5. **TRD and DESIGN words:** the bridge pull request changes TRD §5.3's Channels row and DESIGN §11's two lines to
   the words in "Concerns". **Answer: yes**; the bridge pull request's file list gains `TRD.md` and
   `docs/design/DESIGN.md`.

Raised by the EGM review (2026-12-24), answered yes by the owner the same day:

6. **Desktop's Channels filter:** fork requirement 1 gives every followed channel a chat row, so a channel with no
   post yet appears in the Updates tab. Desktop's Channels filter shows every channel chat, so those channels would
   appear there too, as rows with no message. The spec says desktop stays as it is. Suggestion: accept it for
   desktop, since the rows are channels the owner really follows. Keeping them off desktop needs a second list
   beside the chat rows, which the plan rejected ("Rejected alternatives"). **Answer: yes.**

## Decided while building

None.
