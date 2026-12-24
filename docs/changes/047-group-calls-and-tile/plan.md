# Plan: group calls and the Quick Settings tile

**Status:** Draft
**Triage:** [TR-075](../../triage.md) · **Spec:** [spec.md](spec.md) · **Branch:** `feature/qs-tile-data`,
`feature/group-calls-bridge`, then `feature/group-calls-data`, from `main`; part 2 on `feature/group-calls-screens`
(see "Two parts")
**EGM review:** not run

<!-- Status becomes: Agreed (engineer, YYYY-MM-DD) | Building | Built | Merged (PR n) | Dropped: reason.
     EGM review becomes the result line written by the egm-gate skill, or: skipped (role, YYYY-MM-DD): reason.
     It must be one of those two before the status is Agreed.
     No file changes before Agreed. Ready when someone else could build from this alone, without making a choice. -->

## Detailed Implementation Plan

### Two parts

Like items 13 to 25, this plan holds only what the UI overhaul does not touch (CLAUDE.md, the cycle, rule 10).

- **Part 1, this plan:** the fork pull request (the group switch), the bridge's group call commands and fields, the
  model types, the group call rules (the switch, starting, the question, ringing, the screen's state, leaving, no
  answer, call links, stalls, Voice only, missed group calls, locked groups), the Quick Settings tile's state rules
  and its service class, the notification builders' group texts, and the strings they use. Nothing in part 1
  registers a service, adds a tile, posts a notification, changes a manifest or shows a screen, so nothing new shows
  and nothing rings.
- **Part 2:** the group call screen, the grid, the ringing screen's group lines, the "In this call" sheet, the
  question dialog, the call link sheet, the Voice and Video buttons in the group's top bar and Group info, the group
  switch row in Settings › Notifications and the "Add to Quick Settings" row on Linked device (item 28's screens),
  registering the tile service and the call link chooser in the manifest, the screenshots and the hands-on runs.
  "Part 2" lists what it will hold; it goes back to the owner before it is built.
- **When:** part 2 is written once the overhaul is done and items 22, 25, 26 and 28's part 2 have merged. Building
  either part starts after that, in the owner's own Claude Code session; nothing is built in this environment (owner,
  2026-12-22).

**Words used here.** As spec 047's, plus: `calls.rs` is `core/zapfast/src/calls.rs`; `worker/calls.rs` is
`core/zapfast/src/backend/worker/calls.rs`; other fork paths are from `core/zapfast/src/`. **Item 25's plan** is
[plan 040](../040-voice-calls/plan.md) (agreed); its class names (`CallRepository`, `CallSession`, `CallWho`,
`PhoneOnlyCalls`, `MissedCalls`, `CallLogRepository`, `CallNotifications`, `TelecomCalls`, `CallService`) are used
as it defines them. **Item 26's plan** is change 042's plan part 1, not written yet; where this plan needs one of its
names, it says so.

### What part 1 needs from earlier items

- **Item 25's part 1** (plan PR 112, agreed): everything above, its two fork pull requests and its bridge contract
  (`FfiCall`, `FfiCallEntry`, `FfiCallRefusal`, `call_cancels`, `CancelCall`).
- **Item 26's part 1** (change 042, plan not yet written): its fork pull request (the camera seam, and a video call
  that starts with the camera off, spec 042 "The fork change" step 5), `StartCall` with `video`, `SetCallCamera`, and
  its remote-frame event. Slice C's parts of this plan wait for it ("Slice C and item 26").
- **Item 22's part 1** (plan PR 121, agreed): `ChatSummary.group: GroupDetails?` and `GroupRepository`, for the
  members, a left group and the announcement flag.
- **Item 28's spec** (PR 117, accepted): Settings › Notifications and Linked device, where part 2 puts the two rows.
- **Item 23's part 1** (plan PR 122, agreed): `KnownChat.locked` and the Locked chats folder, for locked groups.
- **Item 15's part 1** (plan PR 60, agreed): the link handling that sends a `call.whatsapp.com` link here.
- **Change 006:** `ConnectionStatus` and `connectionStatus(state, usable)` (`data/ConnectionStatus.kt`),
  `LinkedStore`, `NetworkMonitor` and `ConnectionService`, for the tile.

### What the fork already does (the fork's `android-core` at f3e6f0b)

Checked for the spec's "Where each behaviour comes from" and for this plan:

- **The switch today:** `calls::GROUP_CALLS_ENABLED` (`calls.rs` 1622, `true` at f3e6f0b; item 25's second fork pull
  request makes it `cfg!(feature = "desktop")`), read only through `group_calls_enabled()` (1633), which a test can
  override on its own thread (`override_group_calls`, 1641). The core reads it in three places: `start_call` sends a
  group chat to `start_group_call` only when on (`worker/calls.rs` 235); `join_call_link` refuses with
  `CALL_LINKS_OFF` when off (408); `call_signaling` sends a group offer to `ring_on_phone_only` when off (776). The
  answer path does not read it, so a call that is ringing or up when it changes goes on as it was.
- **Starting:** `Command::StartCall` to a group chat runs `start_group_call` (`worker/calls.rs` 322): busy or not
  connected gives `not_placed()` (the second with `Event::Error("ZapFast is not connected to WhatsApp")`); otherwise
  `Call::place_group` and a `CallRuntime` in phase `Placing` until the call server's answer comes back as
  `CallRuntimeEvent::GroupStarted`. `Call::group_started` (`calls.rs` 2318) applies the roster snapshot and moves on;
  the phase stays `Dialing` or `Ringing` until `someone_answered` (2352) sees another person joined, then
  `Connecting`, then `Active`.
- **The 427 refusal:** `GroupRefusal::of` (`calls.rs` 2265) marks `not_enabled`; the worker sends
  `Event::Error(group_refusal_text(..))` (`worker/calls.rs` 673, 1411), which is exactly
  `calls::GROUP_CALLS_NOT_ENABLED` for it and "The call could not be started: {detail}" for any other refusal, then
  the `Failed` update for the call.
- **Call links:** `Command::JoinCallLink { token, video, generation, cancel }` (`backend.rs` 567) runs
  `join_call_link` (`worker/calls.rs` 396): the update's `chat` is empty and `group.link` is true; the join's answer
  comes back as `CallRuntimeEvent::LinkJoined`; a refusal sends `Event::Error("The call link could not be joined:
  {error}")` (668) and the `Failed` update. Hanging up while joining aborts the join (`Call::cleanup`, 2780).
- **The roster:** `CallUpdate.group: Option<GroupCall>` (`calls.rs` 192) with `caller: Option<String>`,
  `participants: Vec<Participant { id, joined, video }>` and `link` (201-219); the ids are chat ids
  (`Worker::canonical`), the account itself left out. A newer roster replaces the old one (`CallAction::GroupUpdate`,
  2819).
- **Several-person calls:** `offer_chat` (`worker/calls.rs` 833) rings an offer with a roster and no group under the
  creator's 1:1 chat; its update has `group: Some(..)` and a person's chat id.
- **A member's answer:** in a group call, `Reject`, `PreAccept` and `Accept` from one member change nothing
  (`calls.rs` 2826-2832); the roster says who is on it.
- **The end:** a `<terminate>` with reason `group_call_ended` ends the call (`calls.rs` 3702, test at 5387).
  `Call::hangup` (2746) sends `<terminate>` when the call has a handle and `<reject>` while ringing, and records
  `NoAnswer` for an outgoing call that never connected (2770-2775). `RING_LIMIT` (58) and `ring_lapsed` (3275) apply
  to incoming calls only.
- **Pictures:** `Event::CallVideo { local, remote, from }` (`backend.rs` 1653) tags each remote picture with the
  sender's chat id on a group call; at most `MAX_REMOTE_STREAMS = 16` people's pictures are decoded (`calls.rs` 539).
  `require_video` (510) refuses a video call without its video pipeline.
- **The call log:** `Content::Call { video, status, duration, group, participants: Option<u32> }` (`model.rs` 927);
  a call joined through a link is filed under `model::CALL_LINK_CHAT` (954, `worker/calls.rs` 1058, 1172), a
  several-person call under its creator's chat with `group: true`. `participants` counts the account once.
- **No community flag:** the core's chat has `read_only` (an announcement group the account cannot post in, `model.rs`
  295) and `left`, and nothing that marks a community's announcements group; such a group is announce-only, so
  `read_only` covers it.
- **WhatsApp's limit:** WhatsApp's own pages give 32 people for group voice and video calls
  ([WhatsApp blog](https://blog.whatsapp.com/improved-calling-on-whatsapp)), the owner included. The build session
  checks the page again and records the number in `build.md`; `GROUP_CALL_LIMIT = 32` follows it.

### Fork requirement

One fork pull request on `Mrunal-Shah7/zapfast`, branch `android-core`, made by the owner from their computer
(CLAUDE.md), rebased on item 25's two and item 26's one and going in after them. This repository moves its submodule
pointer once, in the bridge pull request, after it has merged. Desktop behaviour stays unchanged: the desktop never
sends the command and its default stays on.

Touches `calls.rs`, `backend.rs` and `backend/worker.rs`'s command dispatch, and the doc comments that name the
constant (`backend.rs` 1643, `worker.rs` 1850, `demo.rs` 2722, `app/calls.rs` 558, `ui/conversation.rs` 5485).

1. **`calls.rs`:** `GROUP_CALLS_ENABLED` goes. In its place `static GROUP_CALLS: AtomicBool =
   AtomicBool::new(cfg!(feature = "desktop"))`, documented with the old constant's text and "the app sets it with
   `Command::SetGroupCalls`"; `pub fn set_group_calls(on: bool)` stores it (`Ordering::Relaxed`, read on the worker
   thread); `group_calls_enabled()` reads the test override first, as now, then the static.
2. **`backend.rs`:** `Command::SetGroupCalls(bool)`, documented as "turns group calls on or off from the next call;
   a call ringing or up is not touched".
3. **`backend/worker.rs`:** the dispatch calls `calls::set_group_calls(on)` and logs "group calls on" or "group calls
   off", nothing more.
4. **Tests** (`--no-default-features --features core`): `group_calls_start_off_in_core_and_on_in_desktop` (the
   default per feature, each under its own feature), `set_group_calls_turns_each_reader` (off then on: a group
   `StartCall` gives `not_placed()` then reaches `start_group_call`; `JoinCallLink` gives `CALL_LINKS_OFF` then
   joins; a group offer takes `ring_on_phone_only` then rings), `a_call_ringing_or_up_is_kept_when_the_switch_changes`
   (a group call ringing, then off, then answered; one up, then off, still up), `the_test_override_still_wins`; the
   existing group call tests, unchanged, keep `override_group_calls`.
5. **Checks:** `cargo clippy` and `cargo test` for both feature sets, as the fork's CI does.

### Bridge contract (`rust/zapfast-ffi/src/`)

- **`api.rs`:**
  - `CoreConfig` gains `group_calls: bool`;
  - `FfiCommand::SetGroupCalls { on: bool }`; `JoinCallLink { token: String, video: bool, generation: u64 }`;
    `StartCall` keeps item 25's and item 26's fields (a group chat id starts a group call);
  - `FfiCall` gains `roster: Option<FfiRoster>` and `group_not_enabled: bool`; item 25's `group` stays and is
    `roster.is_some()`;
  - `FfiRoster { caller: Option<String>, people: Vec<FfiPerson>, link: bool, several: bool }`, `FfiPerson { chat:
    String, joined: bool, video: bool }`;
  - `FfiCallEntry` gains `link: bool`, `several: bool` and `people: Option<u32>` (the core's `participants`);
  - the hand-written `Debug`s print the roster's counts only (joined, rung, video), never a chat id or a token.
- **`core.rs`:**
  - `spawn` calls `zapfast::calls::set_group_calls(config.group_calls)` before `Backend::spawn`, so the core knows
    before it connects (spec AC-2);
  - `send` handles `SetGroupCalls` before `map::command` by calling `set_group_calls` at once and also sending
    `Command::SetGroupCalls`, so the worker logs it;
  - `JoinCallLink` makes a cancel flag as item 25's `StartCall` does, kept in `call_cancels` under its generation;
    item 25's `CancelCall` then cancels a join as it cancels a start;
  - the event pump holds one flag, `group_refused`: an `Event::Error` whose text equals
    `zapfast::calls::GROUP_CALLS_NOT_ENABLED` (the constant itself, so a change of the core's words changes both)
    sets it and is not passed on; the next `Event::Call` whose phase is `Failed` and whose `group` is some is mapped
    with `group_not_enabled = true`, and the flag clears. An `Event::Error` equal to `zapfast::calls::CALL_LINKS_OFF`
    is dropped (the app checks the switch before it sends a join). The core's other call errors pass on as
    `FfiEvent::Error`, which only the linking screen reads (`LinkViewModel`), and no call screen shows.
- **`map.rs`:**
  - `call()` maps `group` to `FfiRoster`: `caller` and each participant as they are; `link` from `group.link`;
    `several` is `!link` and the update's chat is a person's (`ChatKind::from_id` is `Direct`);
  - `CallLog` entries: `link` is the message's chat equal to `zapfast::model::CALL_LINK_CHAT`; `several` is `group`
    and a person's chat; `people` is `participants`;
  - `SetGroupCalls` and `JoinCallLink` are listed in `exposed()`.
- **Slice C:** item 26's remote-frame event gains `from: Option<String>`, the core's `CallVideo.from`, `None` for a
  1:1 call. If item 26's plan already carries it, nothing is added.
- **`logging.rs`:** `scrubbed` also masks the part after `call.whatsapp.com/<kind>/` as `<token>`.
- **Tests (`tests.rs`):** `core_config_sets_group_calls_before_start`, `set_group_calls_reaches_the_core_at_once`,
  `join_call_link_maps_and_cancels_by_generation`, `roster_maps_caller_people_link_and_several`,
  `the_427_error_marks_the_next_failed_group_update_only`, `call_links_off_error_is_dropped`,
  `other_call_errors_pass_as_errors`, `call_log_maps_link_several_and_people`, `debug_hides_rosters_and_tokens`,
  `scrubber_masks_call_link_tokens`; slice C: `remote_frames_carry_their_sender`.

### Modules

- **`:core:model`:** the roster types and the group fields on item 25's types.
- **`:core:bridge`:** the commands, `GroupCallsAtStart` (the switch's value the launcher reads) and the mapping.
- **`:core:data`:** the group call rules under `data/calls/group/`, and the group switch's store.
- **`:core:notifications`:** the group texts in item 25's builders.
- **`:service`:** the tile under `service/tile/`; `ConnectionRunning`; item 25's `TelecomCalls` and `CallService`
  edits.
- **`:feature:calls`, `:feature:settings`:** nothing in part 1.

### Files that change

Part 1 only. Roots, under `android/`, as item 25's plan gives them (`model/`, `bridge/`, `data/`, `testing/`,
`notify/`, `service/`). Other paths are from the repository root. Tests sit under each module's `src/test/kotlin/`,
in the same package.

| File | Change |
|---|---|
| `core/zapfast` | submodule pointer moved once, to the fork's merge of the pull request |
| `rust/zapfast-ffi/src/api.rs`, `core.rs`, `map.rs`, `logging.rs`, `tests.rs` | "Bridge contract" |
| `model/Calls.kt` (item 25) | edited: "Model" |
| `bridge/CoreBridge.kt`, `bridge/RealCoreBridge.kt`, `bridge/CallMappers.kt` (item 25) | edited: `fun setGroupCalls(on: Boolean)`, `fun joinCallLink(token: String, video: Boolean, generation: Long)`; the roster and entry fields mapped |
| `bridge/CoreLauncher.kt` | edited: `AndroidCoreLauncher` takes `GroupCallsAtStart` and sets `CoreConfig.groupCalls` from it |
| `bridge/GroupCallsAtStart.kt` | new: `fun interface GroupCallsAtStart { fun on(): Boolean }` |
| `testing/FakeCoreBridge.kt` (item 25) | edited: `emitCall` takes a roster; `groupCalls` records each `setGroupCalls`; `joinedLinks` records each join; a scripted 427 |
| `testing/FakeRosters.kt` | new: the spec's "fake core" list: rosters that grow and shrink, rung people joining, no caller, several-person, a link joined and refused, 17 cameras on, per-person frame times |
| `data/calls/group/GroupCallSettings.kt` | new: "The group switch" |
| `data/calls/group/GroupCallRules.kt` | new: "Where the buttons show" |
| `data/calls/group/GroupCallStarter.kt` | new: "Starting" |
| `data/calls/group/GroupCallState.kt` | new: "The group call's state" |
| `data/calls/group/GroupNoAnswer.kt` | new: "No answer" |
| `data/calls/group/CallLinks.kt` | new: "Call links" |
| `data/calls/group/GroupVideo.kt` | new: "Pictures, stalls and Voice only" |
| `data/calls/group/PeopleAnnouncements.kt` | new: "TalkBack announcements" |
| `data/calls/CallRepository.kt`, `PhoneOnlyCalls.kt`, `MissedCalls.kt`, `CallLogRepository.kt`, `CallsLifecycle.kt`, `CallsModule.kt` (item 25) | edited: "Item 25's classes" |
| `android/core/data/src/main/res/values/strings.xml` | edited: "Words" |
| `notify/calls/CallNotifications.kt`, `CallIntents.kt` (item 25) | edited: "Notifications" |
| `android/core/notifications/src/main/res/values/strings.xml` | edited: "Words" |
| `service/calls/TelecomCalls.kt`, `CallService.kt`, `ServiceCallIntents.kt` (item 25) | edited: "Telecom and the service" |
| `service/ConnectionService.kt`, `service/ConnectionRunning.kt` (new) | edited and new: "The Quick Settings tile" |
| `service/tile/TileState.kt`, `ConnectionTileService.kt`, `TileRequest.kt` | new: "The Quick Settings tile" (not registered) |
| `android/service/src/main/res/values/strings.xml` | edited: `tile_label`, `tile_off` |
| `docs/system-review/03-conversation-and-messaging.md`, `05-chat-info-groups-and-contacts.md`, `06-calls.md`, `08-notifications-and-system.md`, `09-settings-privacy-and-security.md`, `10-platform.md` | edited: the new files, the fork change, the planned-changes rows |
| `TRD.md` | edited: "Document edits" |
| `CLAUDE.md` | edited: the test counts |
| `docs/changes/047-group-calls-and-tile/build.md`, `docs/handover.md`, `docs/triage.md` | new and edited, as every build does |

Migrations: none. One new DataStore file (`group_calls.pb`) starts empty, read as on.

### Model (`model/Calls.kt`)

- `data class RosterPerson(chat: ChatId, joined: Boolean, video: Boolean)`.
- `data class Roster(caller: ChatId?, people: List<RosterPerson>, link: Boolean, several: Boolean)`, with `joined`
  (the joined people in roster order), `rung` (the others) and `cameras` (joined with `video`).
- `LiveCall` gains `roster: Roster? = null` and `groupNotEnabled: Boolean = false`; item 25's `group` becomes
  `roster != null`.
- `CallEntry` gains `link: Boolean = false`, `several: Boolean = false`, `people: Int? = null`.
- `RefusalWords` gains nothing: the 427 is read from `LiveCall.groupNotEnabled` (below).
- Every `toString` prints counts only: `Roster(joined=4, rung=2, cameras=1, link=false, several=false)` (AC-25).

### The group switch (`GroupCallSettings.kt`, slice A)

- `@Singleton class GroupCallSettings @Inject constructor(@ApplicationContext context, bridge: CoreBridge,
  @ApplicationScope scope)`: a `DataStore<Boolean>` in `group_calls.pb`, default `true`; `val on: StateFlow<Boolean>`;
  `suspend fun set(on: Boolean)` stores it and calls `bridge.setGroupCalls(on)`.
- **At core start:** it implements `GroupCallsAtStart`; `on()` returns the stored value, read once with
  `runBlocking(Dispatchers.IO)` on its first call and kept in a `@Volatile` field after; the launcher calls it on the
  lifecycle dispatcher, never the main thread. So every core start carries the switch in `CoreConfig`, before the
  core connects (spec AC-2).
- **Unlink:** item 25's `CallsLifecycle` sets it back to `true` on `Running(Unlinked)` (spec "Stored").
- **Changing it** sends `SetGroupCalls` only; a session that is live or ringing is not touched (spec, from the next
  call).
- Test: `GroupCallSettingsTest` (default on; set off and on sends each; kept across a new instance; reset on unlink;
  the start value read once and not on the main thread).

### Where the buttons show (`GroupCallRules.kt`, slice B)

`fun groupCallButtons(chat: ChatSummary, settings: Boolean, videoReady: Boolean): GroupButtons` with
`GroupButtons(voice: Boolean, video: Boolean)`:

- none when the switch is off, `chat.left`, `chat.readOnly` (an announcement group the owner cannot post in, which
  covers a community's announcements group, "What the fork already does"), or the group's members are known and none
  (the owner's own ids left out, `bridge.ownIds`);
- `video` only when `videoReady` (`GroupVideo.READY`, below);
- shown when not connected; the tap gives item 25's `NotConnected` (spec "Not connected").
- Test: `GroupCallRulesTest` (each row, members not loaded yet shows them, video only when ready).

### Starting (`GroupCallStarter.kt`, slice B)

`@Singleton class GroupCallStarter @Inject constructor(calls: CallRepository, groups: GroupRepository, names,
settings: GroupCallSettings, bridge: CoreBridge)`:

- **`suspend fun ask(chat: ChatId, video: Boolean): GroupQuestion`** builds the dialog's content, sending nothing:
  - members are item 22's `GroupRepository` members for the chat, the owner's ids left out; when the core has not
    loaded them, it asks item 22's repository to load them and waits up to 10 seconds (plan question 2);
  - `GroupQuestion.Ask(name, members: Int?, video)` (`members == null` when still unknown);
  - `GroupQuestion.TooBig` when members + 1 > `GROUP_CALL_LIMIT` (32, "What the fork already does");
  - `GroupQuestion.Refused(PlaceResult)` for item 25's `CallUp` and `NotConnected`.
  The count is the one at this moment; the dialog keeps it while open (spec "Rules and edge cases").
- **`fun call(chat: ChatId, video: Boolean): PlaceResult`** (after Call): item 25's `CallRepository.placeGroup` (below).
  A second `call` while the session is live answers `CallUp`, so two taps start one call.
- **`fun callBack(entry: CallEntry)`** for the Calls tab and the missed notification: `ask(entry.chat, entry.video)`;
  several-person and link entries have no call back (spec "The Calls tab").
- Test: `GroupCallStarterTest` (counts 1, 6 and 40; the 32 rule at 31 and 32 members; members loaded late and not at
  all; the count kept while the members change; Cancel sends nothing; two `call`s start one; call back from each
  entry kind).

### The group call's state (`GroupCallState.kt`, slices A and C)

A pure function `groupCallState(session: CallSession, now: Long, startedHere: Boolean): GroupCallView`, so part 2's
screens, the ongoing notification and TalkBack read the same words:

- **Title:** the group's name; a several-person call "Maya and 3 others" (the caller's first name, then the roster's
  other people counted, `call_several_title` plural); a link call "Call link"; a locked group "Locked chat".
- **Line under the title, ringing only:** "Maya is calling" from `roster.caller` by the F-CON-1 rule, or "Group call"
  when it is `null`.
- **State line:** `Placing` and started here: "Calling…"; `Placing` through a link: "Joining…"; `Dialing` or
  `Ringing` started here: "Ringing N people…", N the roster's rung people (the question's count while the roster is
  still empty); `Connecting` and `Accepted`: "Connecting…"; `Active`: "4 in call · 12:04" (joined people + the
  owner, then item 25's length words); held: "On hold"; ringing: "Group voice call" or "Group video call".
- **People row:** joined people in roster order, then rung ones flagged `ringing`; each with its first name and
  photo; a locked group gives the count only. Rung people rung for longer than 2 minutes are left out (plan
  question 1).
- **"In this call":** "You", then joined people, then rung people, each by the F-CON-1 rule; a privacy id is
  "Unknown"; a locked group "You" and the count.
- **Ringing avatars:** up to three joined people and "3 in call" (the owner not counted), none when nobody has joined.
- **Ongoing notification text:** "Family · 4 in call", or "Locked chat · 4 in call".
- Test: `GroupCallStateTest` (each phase started here, rung and through a link; caller and none; several-person;
  locked; 1, 4, 12 and 40 people; privacy ids; rung people dropped after 2 minutes; the counts with and without the
  owner).

### No answer (`GroupNoAnswer.kt`, slice A)

- Started when a group session the owner started reaches `Dialing` or `Ringing` (the call server took it); after
  2 minutes with no one joined (`roster.joined` empty and the phase not past `Ringing`), it calls
  `CallRepository.end()` once. The core's `hangup` records `NoAnswer` for an outgoing call that never connected, and
  item 25's `CallEnds` shows "No answer". Cancelled when someone joins or the session ends.
- **Calling… too long:** item 25's 15-second rule for a call the core never answered holds until the core's first
  update for the generation. After that, a group session still `Placing` (the call server has not answered) 30
  seconds after `place` ends with item 25's `CouldNotConnect`, by `end()`.
- Test: `GroupNoAnswerTest` (virtual time: 1:59 nothing, 2:00 one hang-up; someone joins at 1:30; ended before;
  the 30-second `Placing` end; a call link and an incoming call never get the timer).

### Call links (`CallLinks.kt`, slice D; video links in slice C)

- **`fun parseCallLink(uri: Uri): CallLink?`:** `https://call.whatsapp.com/voice/<token>`, `/audio/<token>` (voice) or
  `/video/<token>` (video), the token the last path part, letters, digits, `-` and `_` only, 1 to 64 characters;
  anything else is `null`, and item 15 handles it as a web link. `CallLink(token, video)` with `toString() =
  "CallLink(video=…)"`.
- **`fun linkQuestion(link): LinkQuestion`:** `SwitchOff` (the snackbar with Settings), `VideoNotReady` ("Open this
  video call link on your phone", before slice C), `CallUp`, or `Ask(video)`.
- **`fun join(link): PlaceResult`** (after Join): `CallRepository.joinLink`.
- Test: `CallLinksTest` (each kind; bad tokens; a query or a fragment; http; another host; the four questions).

### Pictures, stalls and Voice only (`GroupVideo.kt`, slice C)

- `const val READY = false` until slice C's build step sets it `true` (spec "Before slice C ships"); read by the
  buttons, `CallLinks`, `PhoneOnlyCalls` and the Calls tab's row button.
- `class GroupVideoState(clock)`: per person, the time their last frame arrived (from item 26's remote-frame event's
  `from`, "Bridge contract"); `fun tiles(roster): List<Tile>` with `Tile(chat, picture: Boolean, paused: Boolean)`:
  `picture` when the person's `video` is on, they are among the first 16 with video in roster order, and Voice only
  is off; `paused` when `picture` and no frame for `STALL_AFTER = 2 s`.
- **The chip:** `choppy` when `CHOPPY_PEOPLE = 3` different people have each been `paused` at least once within
  `CHOPPY_WINDOW = 60 s`; `voiceOnly` set by the chip's Voice only and cleared by Show video, for this session only;
  it hides pictures and sends nothing (the owner's camera stays as set, spec question 10).
- **Grid layout** (part 2 draws it): `fun gridColumns(count: Int, landscape: Boolean)`: 1 → 1 by 1; 2 → 1 by 2
  (2 by 1 in landscape); 3 or 4 → 2 by 2; 5 or 6 → 2 by 3; 7 or more → 2 columns, 6 rows visible, scrolling.
- **Picture-in-picture source:** the one person with `picture` when exactly one; otherwise the group's photo and the
  count; no pictures at all → item 26's return bar.
- **The owner's camera:** every group session starts with the camera off: `placeGroup`, `answer` and `joinLink` never
  send `SetCallCamera(true)`; only the camera button does (AC-5).
- Test: `GroupVideoTest` (virtual time: a picture paused at 2.0 s and back on the next frame; three people within a
  minute and two people; a fourth after 61 s; Voice only and Show video; the 17th camera shows an avatar and is not
  paused; the grid table; the picture-in-picture source; no camera command from start, answer or join).

### TalkBack announcements (`PeopleAnnouncements.kt`, slice A)

- From roster changes: "Sam joined", "Sam left", "2 people joined", "2 people left"; at most one every 5 seconds,
  changes in a window merged into one line; none for a locked group (the count only, "4 in call"). Part 2 sends them
  as polite announcements.
- The people row's description: "4 in call: Maya, Sam, Ade. Ringing: Lin. Double-tap to see everyone."
- Test: `PeopleAnnouncementsTest` (one change; three in 5 seconds merged; locked; the row's words).

### Item 25's classes

- **`CallRepository`:**
  - `fun placeGroup(chat: ChatId, video: Boolean): PlaceResult`: item 25's checks for `CallUp` and `NotConnected`,
    then a generation, a session at `Placing` with an empty roster and `startedHere`, `AppSound.claim`, and
    `StartCall { chat, video, generation }`; `NoButton` when the switch is off or the chat is not a group.
  - `fun joinLink(link: CallLink): PlaceResult`: the same, with `JoinCallLink`.
  - `end()` before the call server answered, or while a link is joining, sends `CancelCall` then `HangupCall`, as
    item 25's `end()` does; Leave is `end()`.
  - `decline()` on a group ring sends `DeclineCall` as for 1:1; the session ends `Declined`.
  - **The 427:** a `Failed` update with `groupNotEnabled` sends `PlaceResult.GroupCallsNotEnabled` on `placeErrors`
    (the spec's words), clears the session with no end words, and ignores the rest of that generation. Any other
    `Failed` group start sends item 25's `CouldNotConnect`; a failed link join sends `PlaceResult.LinkFailed`
    ("Couldn't join this call. The link may have expired.").
  - **"You left":** a group session the owner ended with `end()` after it was active shows `CallEnd.YouLeft` for
    2 seconds; `group_call_ended` gives item 25's `CallEnded`.
  - **Locked groups:** `CallWho` for the group chat, as item 25 does for a person (`bridge.known` with `locked`); a
    several-person call uses the creator's chat; a link call is never locked.
  - **The owner removed from the group:** nothing ends the session; only `GroupCallRules` hides the buttons after
    (spec "Rules and edge cases", assumed WhatsApp's rule; see "Risks").
- **`PhoneOnlyCalls`:** a group video ring while `GroupVideo.READY` is false is shown as the "Group video call ·
  answer on your phone" notice, and nothing is sent: no answer, no decline; the core's ring ends at the primary
  phone's answer or its 2-minute limit, as a missed call (AC-27). With the switch off the core already sends every
  group offer to the phone-only path.
- **`MissedCalls`:** a group's `MissedNotice` carries the caller (`roster.caller` at the end) and `video`; Call back
  for a group goes through `GroupCallStarter.callBack` (a notification cannot ask, so it opens the question), and
  shows only when the switch is on and, for video, `GroupVideo.READY`.
- **`CallLogRepository`:** rows gain `link`, `several` and `people`; a group row's `callBack` is `video` only when
  `GroupVideo.READY`, none with the switch off; several-person and link rows have no call back; a link row's tap does
  nothing.
- **`CallsLifecycle`:** resets the switch on unlink.
- **`CallsModule`:** binds `GroupCallsAtStart` → `GroupCallSettings`.

### Notifications (`CallNotifications.kt`, `CallIntents.kt`)

- **Ringing** (a group): `CallStyle.forIncomingCall` with a `Person` named for the group (or "Locked chat" with the
  `lock` icon), the text "Maya is calling" or "Group call", and the sub-text "Group voice call" or "Group video call ·
  Experimental"; Answer and Decline only, no reply actions (spec question 1).
- **Ongoing:** the text from `groupCallState` ("Family · 4 in call").
- **Missed:** "Missed group voice call from Maya", "Missed group video call from Maya", or the two without a caller;
  the count for more than one; Call back and Message; locked as item 25.
- **`CallIntents`** gains `groupCallBack(chat: ChatId, video: Boolean): PendingIntent`, a `MainActivity` launch with
  `destination=group_call_question` that part 2 reads.
- Test: `CallNotificationsTest` gains the group builds (each text, locked, no reply actions, Call back hidden with the
  switch off).

### Telecom and the service (`TelecomCalls.kt`, `CallService.kt`, `ServiceCallIntents.kt`)

- **`TelecomCalls`:** a group session's `displayName` is the group's name, "Maya and 3 others", "Call link" or "Locked
  chat"; `CALL_TYPE_VIDEO_CALL` for a video call (item 26's), audio otherwise; the disconnect table as item 25's, with
  `YouLeft` as `LOCAL`.
- **`CallService`:** the ongoing text as above; nothing else changes.
- **`ServiceCallIntents`:** `groupCallBack` as above.
- Test: `TelecomCallsTest` and `CallServiceTest` gain a group session each.

### The Quick Settings tile (`service/tile/`, `ConnectionRunning.kt`; slice E)

- **`ConnectionRunning`** (`@Singleton`, `:service`): `val running: StateFlow<Boolean>`; `ConnectionService` sets it
  `true` once it is in the foreground (`onStartCommand`, after `startInForeground` answers true) and `false` in
  `onDestroy`. In a process started only for the tile it is `false`.
- **`fun tileState(linked: Boolean, running: Boolean, state: CoreState, usable: Boolean): TileState`**, the spec's
  rules in order: not linked → `TileState(R.string.connection_not_linked, active = false)`; not running →
  `TileState(R.string.tile_off, false)`; otherwise `connectionStatus(state, usable)`'s text, `active` only for
  `Connected`. The strings are change 006's resources.
- **`ConnectionTileService : TileService`** (`@AndroidEntryPoint`), with `LinkedStore`, `ConnectionRunning`,
  `CoreBridge` and `NetworkMonitor` injected:
  - `onStartListening`: collects `combine(linked.linked, running.running, bridge.state, monitor.network)` into
    `tileState` and updates `qsTile` (label `tile_label` "ZapFast", subtitle the state's text, the `bolt` icon, state
    `STATE_ACTIVE` or `STATE_INACTIVE`, never `STATE_UNAVAILABLE`); `onStopListening` cancels the collector. Reading
    these starts neither the service nor the core: `bridge.state` is a `StateFlow` the bridge holds whether or not the
    core runs.
  - `onClick`: opens `MainActivity` and closes the panel: `startActivityAndCollapse(PendingIntent)` on Android 14 and
    later, `startActivityAndCollapse(Intent)` before; when locked, `unlockAndRun` first. Opening `MainActivity`
    starts the connection as every open does; the tile itself sends nothing.
  - **Long press:** Android sends `android.service.quicksettings.action.QS_TILE_PREFERENCES` to an activity that
    declares it; part 2 adds it to `MainActivity` with `destination=linked_device`, behind app lock.
  - Its `toString`s and logs name the state only (AC-25).
- **`TileRequest`:** `suspend fun request(context): TileRequestResult` on Android 13 and later:
  `StatusBarManager.requestAddTileService` with the component, label and icon; the result (`Added`, `AlreadyAdded`,
  `NotAdded`); `Steps` on Android 12, where part 2's row shows the steps sheet. Called only from that row.
- Test: `TileStateTest` (every row in order; active only for Connected); `ConnectionTileServiceTest` (Robolectric:
  the tile follows each change while listening, stops after; a tap's intent; binding with the service stopped leaves
  `ConnectionService` unstarted and the bridge stopped); `ConnectionRunningTest` (set at foreground, cleared at
  destroy); `TileRequestTest` (the three answers; Android 12 gives `Steps`).

### Slice C and item 26

Slice C's parts of part 1 (the remote frame's `from`, `GroupVideo`, the video question, `READY`) are written here and
built after item 26's bridge pull request. Where item 26's plan names its remote-frame event or its camera command
differently, the build session uses item 26's names and records them in `build.md` (plan question 4). Until then,
`READY` stays `false`.

### Words

In `:core:data`'s `strings.xml`: `group_call_switch` ("Group calls (experimental)"), `group_call_switch_text` ("Ring,
answer and join group calls here. Video may freeze."), `group_call_experimental` ("Experimental"),
`group_call_is_calling` ("%s is calling"), `group_call_no_caller` ("Group call"), `group_call_voice` ("Group voice
call"), `group_call_video` ("Group video call"), `call_several_title` (plural, "%1$s and %2$d others"),
`group_call_calling` ("Calling…"), `group_call_ringing_people` (plural, "Ringing %d people…"), `group_call_joining`
("Joining…"), `group_call_in_call` (plural, "%d in call"), `group_call_in_call_time` ("%1$s · %2$s"),
`group_call_you` ("You"), `group_call_ringing_person` ("Ringing"), `group_call_you_left` ("You left"),
`group_call_ask_title` ("Call %s?"), `group_call_ask_video_title` ("Video call %s?"), `group_call_ask_text` (plural,
"This rings its %d members."), `group_call_ask_everyone` (plan question 2), `group_call_ask_camera` ("Your camera
starts off."), `group_call_too_big` (the spec's 32 words, with the limit as `%d`), `group_call_not_enabled` (the
spec's 427 words), `group_calls_off` ("Group calls are off in ZapFast"), `group_call_link_title` ("Call link"),
`call_link_join_voice` ("Join voice call?"), `call_link_join_video` ("Join video call?"), `call_link_strangers`,
`call_link_failed`, `call_link_video_on_phone`, `group_video_paused` ("Picture paused"), `group_video_choppy` ("Video
is choppy"), `group_video_voice_only` ("Voice only"), `group_video_show` ("Show video"), the announcements
(`group_call_joined`, `group_call_left`, plurals for "2 people joined" and "2 people left"), and the people row's
description. In `:core:notifications`': the missed group texts and the ringing sub-texts. In `:service`'s:
`tile_label` ("ZapFast"), `tile_off` ("Off"). The screens' own words come with part 2, in `:feature:calls` and
`:feature:settings`.

### Logging

Each class logs one line per action through `ZapLog` with the kind, the phase or outcome and the roster's counts only
("group call: placed", "group call: ringing joined=2 rung=4", "group call: 427", "group call: no answer", "call link:
joined", "group video: voice only", "tile: Connected"); no generation, chat id, name, number, token or picture
(F-SEC-8, AC-25).

### Order of work

For the owner's Claude Code session, at the time "When" gives.

1. **`feature/qs-tile-data`** (slice E, runs on today's core, can go first): `ConnectionRunning`, `TileState`,
   `ConnectionTileService`, `TileRequest`, the strings, their tests. Not registered.
2. **The fork pull request** (the switch), from the owner's computer, after item 25's two and item 26's one.
3. **`feature/group-calls-bridge`:** the submodule move, "Bridge contract" with its tests, `model/`, `CoreBridge`,
   `GroupCallsAtStart`, `CoreLauncher`, the fakes and their tests. Checks: the core build and the Rust checks; then
   `:core:model`, `:core:bridge` and `:core:testing`; then everything.
4. **`feature/group-calls-data`:** `data/calls/group/` with its tests; the edits to item 25's classes; the
   notifications and the strings; `TelecomCalls`, `CallService` and `ServiceCallIntents`; the system reviews; the
   "Document edits". Still nothing registered, started or posted. `GroupVideo.READY` stays `false`.
5. **Slice C's bridge and data parts,** after item 26's bridge pull request: `from` on remote frames and the
   `GroupVideo` tests against it; `READY` set `true` only in part 2's build, with the screens.
6. **Part 2:** written at the time "When" gives, agreed, then built.

### Risks

- **The fork change touches every place group calls are read:** its tests run each reader with the switch off and
  on, and a call ringing or up across a change; the desktop's tests run unchanged. Riskiest step: 2.
- **The 427 is matched by the core's own constant:** a new kind of group refusal the core reports with other words
  shows item 25's generic message, never the core's text. `the_427_error_marks_the_next_failed_group_update_only`
  pins the order (error, then the `Failed` update).
- **Things only WhatsApp's call server decides** (spec "Risks and limits"), checked in part 2's hands-on run in the one
  group the owner names (AC-24), and recorded in `build.md`: whether the primary phone keeps ringing after a decline
  here; whether Leave on a call still ringing others stops their ringing; whether people who declined stay on the
  roster as rung; whether Call back on a call still running rejoins it or starts another (Call back stays either way,
  spec question 4). If the first two differ from the spec, the build stops and the owner is asked. The owner being
  removed from the group mid-call cannot be tried within AC-24's rules; it stays an assumption, covered only by
  `GroupCallStateTest` on the fake core.
- **A video call with the camera off from its first frame** depends on item 26's fork change (spec 042 step 5); slice
  C's data stays off (`READY = false`) until AC-5's hands-on run passes on both phones.
- **Heat and battery with many pictures:** measured in AC-24's run (plan question 3); a fix that changes the fork comes
  back to the owner.
- **The tile in a cold process:** binding may start ZapFast's process; `Application.onCreate` must not start the
  connection for it. `ConnectionTileServiceTest` checks the service and the core stay stopped; part 2's hands-on run
  checks it on both phones after a force stop.
- **`startActivityAndCollapse(Intent)`** is refused on Android 14 and later; the `PendingIntent` form is used there.

### Proof

These are the criteria part 1 can show. AC-16, AC-19, AC-20, AC-21, AC-24 and AC-26, and the UI and hands-on parts of
the rest, come with part 2. Tests that wait use `TestScope`'s virtual time and a fixed `Clock`.

| Criterion | Shown by |
|---|---|
| AC-1 (data) | `GroupCallSettingsTest`; `GroupCallRulesTest.switchOff`; `CallLinksTest.switchOff`; `CallLogRepositoryTest.groupRowsWithTheSwitchOff`; the fork's `a_call_ringing_or_up_is_kept_when_the_switch_changes` |
| AC-2 | `core_config_sets_group_calls_before_start`; `set_group_calls_reaches_the_core_at_once`; `GroupCallSettingsTest.sendsEachChange` |
| AC-3 (data) | `GroupCallStateTest` (titles, caller lines, several-person, ringing avatars, states); `CallNotificationsTest.groupRinging` |
| AC-4 (data) | `GroupCallStateTest.locked`; `CallRepositoryTest.lockedGroup`; `MissedCallsTest.lockedGroup`; `CallLogRepositoryTest.lockedGroupLeftOut` |
| AC-5 (data) | `GroupVideoTest.noCameraCommandFromStartAnswerOrJoin` |
| AC-6 | `CallRepositoryTest.groupDecline`, `groupElsewhere`; `MissedCallsTest.groupMissed` |
| AC-7 (data) | `GroupCallStateTest` (each phase, people row order, rung dimmed flag, counts) |
| AC-8 (data) | `GroupCallStateTest.inThisCall`; `CallNotificationsTest.groupOngoing` |
| AC-9 | `CallRepositoryTest.youLeft`, `groupCallEnded`, `groupConnectionLost`; `GroupNoAnswerTest` |
| AC-10 (data) | `GroupCallRulesTest` |
| AC-11 (data) | `GroupCallStarterTest` |
| AC-12 | `CallRepositoryTest.group427`, `groupOtherRefusal`, `groupCallUp`; `the_427_error_marks_the_next_failed_group_update_only` |
| AC-13 (data) | `CallLogRepositoryTest` (group, several-person, link rows); `MissedCallsTest` (group texts, one per group, badge); `GroupCallStarterTest.callBack` |
| AC-14 (data) | `GroupVideoTest` (the grid table, 16 pictures, camera-off avatars) |
| AC-15 | `GroupVideoTest` (stalls, the chip, Voice only, Show video) |
| AC-17 (data) | `CallLinksTest`; `CallRepositoryTest.joinLink`, `leaveWhileJoining`, `linkFailed` |
| AC-18 (data) | `TileStateTest`; `ConnectionTileServiceTest`; `ConnectionRunningTest` |
| AC-22 | the bridge tests |
| AC-23 | the fork's tests |
| AC-25 | `CallsLoggingTest` gains the roster and `CallLink` `toString`s; `debug_hides_rosters_and_tokens`; `scrubber_masks_call_link_tokens` |
| AC-27 (data) | `PhoneOnlyCallsTest.groupVideoBeforeSliceC`; `GroupCallRulesTest.videoOnlyWhenReady`; `CallLinksTest.videoNotReady`; `CallLogRepositoryTest.videoRowBeforeSliceC` |
| AC-28 (data) | `GroupCallStateTest` (privacy id, 40 on a link, removed from the group); `CallRepositoryTest.coreNotRunning` |

Commands: the core build and the Rust checks; then, module by module, compile, detekt and unit tests for
`:core:model`, `:core:bridge`, `:core:testing`, `:core:data`, `:core:notifications` and `:service`; then
`spotlessCheck detekt lint test verifyRoborazziDebug`.

Hands-on: none in part 1; part 2 holds AC-24's runs.

### Part 2

Written at the time "When" gives. It will hold:
- **the screens:** the group call screen (voice and video, the grid, the people row, the chip), the "In this call"
  sheet, the ringing screen's group lines, the question dialog, the call link sheet and its snackbars, the Voice and
  Video buttons in the group's top bar (step 3a) and Group info (item 22), and the two rows on item 28's screens
  (the switch, "Add to Quick Settings" with the Android 12 steps sheet), after DESIGN §11 lines only if the owner asks
  (spec question 11);
- **registering:** the tile service in the manifest (`BIND_QUICK_SETTINGS_TILE`, `android.service.quicksettings.
  action.QS_TILE`, the `bolt` icon, `TOGGLEABLE_TILE` false), `QS_TILE_PREFERENCES` on `MainActivity`, the
  `call.whatsapp.com` intent filter (`autoVerify` off, so Android shows the chooser), and the `destination` extras;
- **slice C on:** `GroupVideo.READY = true`, after AC-5's run passes;
- **the screenshots** and the hands-on runs (AC-24's rules), with the checks under "Risks" and the heat and battery
  measurement.

### Document edits

In `feature/group-calls-data` (plan question 5):
- **TRD §7.10:** group calls are turned on and off at run time by `CoreConfig.group_calls` at start and
  `SetGroupCalls` after; the 427 is read from the core's constant by the bridge.
- **TRD §3:** `:service` holds the Quick Settings tile (`service/tile/`).

The PRD and DESIGN are not edited (spec question 11).

### Rejected alternatives

- **A typed 427 event in the fork:** the owner chose the switch alone (spec question 8); the bridge matches the
  core's own constant, which moves with it.
- **Sending the switch only as a command after start:** an offer could arrive before the worker reads it; the start
  value in `CoreConfig` is set before the core connects.
- **Ending a started call that nobody joins inside the core:** a fork change; the app's timer and the core's existing
  `NoAnswer` on hang-up give the same result.
- **Telling the core which pictures to decode:** spec question 12; measured first.
- **The tile reading the connection from the notification:** the notification may be hidden or not yet posted; the
  same flows the controller reads give the same words.
- **A toggle tile:** spec "No switch"; `TOGGLEABLE_TILE` stays off so Android shows no switch.

## Questions for the owner

1. **People rung who never join.** WhatsApp's roster may keep them as "Ringing" after their phones stop. Recommendation:
   after 2 minutes of being rung, leave them out of the people row and the "In this call" sheet; the roster itself is
   unchanged.
2. **A group whose member list hasn't loaded** when you tap Voice or Video. Recommendation: wait up to 10 seconds for
   it, and if it still hasn't come, show "Call Family?" with "This rings everyone in the group." in place of the
   count.
3. **Heat and battery in the hands-on run.** Recommendation: a 10-minute group video call in your named group with as
   many cameras on as its members agree to, noting the phone's heat level and the battery drop. If the phone reaches
   the "severe" heat level, or the battery drops more than 5 % in those 10 minutes, I bring a fix back to you before
   group video ships.
4. **Group video's bridge parts and item 26.** Item 26's plan isn't written yet. Recommendation: keep slice C's bridge
   and data parts in this plan, built after item 26's bridge, using item 26's names where they differ.
5. **The TRD lines** (group calls switched at run time, the tile in the service module). Recommendation: the build
   session makes them in the data pull request, as listed under "Document edits".
6. **EGM review of this plan** (fresh reviewers; the review tool is added to this session only): run it before you
   agree the plan? Recommendation: yes.

## Decided while building

None.
