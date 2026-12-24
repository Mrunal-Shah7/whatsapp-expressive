# Plan: group calls and the Quick Settings tile

**Status:** Agreed (owner, 2026-12-24)
**Triage:** [TR-075](../../triage.md) · **Spec:** [spec.md](spec.md) · **Branch:** `feature/qs-tile-data`,
`feature/group-calls-bridge`, then `feature/group-calls-data`, from `main`; part 2 on `feature/group-calls-screens`
(see "Two parts")
**EGM review:** plan 2026-12-24: 5 blocker, 23 major, 25 nit; 49 fixed, 0 contested, 2 escalated, 2 declined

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
  registers a service, adds a tile, posts a notification, changes a manifest or shows a screen, and the core is
  always started and kept with group calls off (`GroupCallsWired` answers `false`, "The group switch"), so nothing
  new shows and nothing rings.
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
- **Item 15's part 1** (plan PR 60, agreed): `LinkParser.target(link)` and `LinkRouter.open`, which part 1 extends
  with a call link target ("Call links"); item 15's plan has no call link handling of its own.
- **Change 006:** `ConnectionStatus` and `connectionStatus(state, usable)` (`data/ConnectionStatus.kt`),
  `LinkedStore`, `NetworkMonitor` and `ConnectionService`, for the tile.

### What the fork already does (the fork's `android-core` at f3e6f0b)

Checked for the spec's "Where each behaviour comes from" and for this plan:

- **The switch today:** `calls::GROUP_CALLS_ENABLED` (`calls.rs` 1622, `true` at f3e6f0b; item 25's second fork pull
  request makes it `cfg!(feature = "desktop")`), read only through `group_calls_enabled()` (1633), which a test can
  override on its own thread (`override_group_calls`, 1646). The worker reads it in three places: `start_call` sends a
  group chat to `start_group_call` only when on (`worker/calls.rs` 235); `join_call_link` refuses with
  `CALL_LINKS_OFF` when off (408); `call_signaling` sends a group offer to `ring_on_phone_only` when off (776). The
  answer path does not read it, so a call that is ringing or up when it changes goes on as it was. The desktop UI
  also reads it (`app.rs` 8088, `ui/conversation.rs` 5490 and 5508, `ui/calls.rs` 380); those reads stay as they
  are.
- **Starting:** `Command::StartCall` to a group chat runs `start_group_call` (`worker/calls.rs` 322): busy or not
  connected gives `not_placed()` (the second with `Event::Error("ZapFast is not connected to WhatsApp")`), untyped:
  item 25's `Event::CallRefused` covers `start_call`'s 1:1 path only. Otherwise `Call::place_group` (`calls.rs` 2210)
  builds the call in phase **`Dialing`** with a roster holding only the account and no call id, and the worker emits
  that update at once (357-371), before the call server answers: "until then the call reads as calling". The answer
  comes back as `CallRuntimeEvent::GroupStarted`; `Call::group_started` (2319) sets the call id, applies the roster
  snapshot (the people rung) and emits again. The phase stays `Dialing` until `someone_answered` sees another person
  joined, then `Connecting`, then `Active`. An outgoing group call never reaches `Ringing`: a member's `PreAccept` is
  ignored (2826-2832). `Placing` is only the app's own state before the core's first update.
- **The 427 refusal:** `GroupRefusal::of` (`calls.rs` 1680, called at 2265) marks `not_enabled`; the worker sends
  `Event::Error(group_refusal_text(..))` (`worker/calls.rs` 673, 1411), which is exactly
  `calls::GROUP_CALLS_NOT_ENABLED` for it and "The call could not be started: {detail}" for any other refusal, then
  the `Failed` update for the call.
- **Call links:** `Command::JoinCallLink { token, video, generation, cancel }` (`backend.rs` 567) runs
  `join_call_link` (`worker/calls.rs` 396): the update's `chat` is empty and `group.link` is true; the join's answer
  comes back as `CallRuntimeEvent::LinkJoined`; a refusal sends `Event::Error("The call link could not be joined:
  {error}")` (669) and the `Failed` update. `Call::join_link` builds the call in phase **`Connecting`** (`calls.rs`
  2172), and the core's first update says so; the waiting room keeps it there; `link_joined` then moves it to
  `Accepted`, then `Active`. Hanging up while joining aborts the join (`Call::cleanup`, 2781).
- **The roster:** `CallUpdate.group: Option<GroupCall>` (`calls.rs` 192) with `caller: Option<String>`,
  `participants: Vec<Participant { id, joined, video }>` and `link` (201-219); the ids are chat ids
  (`Worker::canonical`), the account itself left out. A newer roster replaces the old one (`CallAction::GroupUpdate`,
  2820).
- **Several-person calls:** `offer_chat` (`worker/calls.rs` 833) rings an offer with a roster and no group under the
  creator's 1:1 chat; its update has `group: Some(..)` and a person's chat id.
- **A member's answer:** in a group call, `Reject`, `PreAccept` and `Accept` from one member change nothing
  (`calls.rs` 2826-2832); the roster says who is on it.
- **The end:** a `<terminate>` with reason `group_call_ended` ends the call (`calls.rs` 3702, test at 5387).
  `Call::hangup` (2746) sends `<terminate>` when the call has a handle and `<reject>` while ringing, and records
  `NoAnswer` for an outgoing call that never connected (2770-2775). `RING_LIMIT` (58) and `ring_lapsed` (3275) apply
  to incoming calls only.
- **Pictures:** `Event::CallVideo { local, remote, from }` (`backend.rs` 1652) tags each remote picture with the
  sender's chat id on a group call; at most `MAX_REMOTE_STREAMS = 16` people's pictures are decoded (`calls.rs` 539).
  `require_video` (510) refuses a video call without its video pipeline.
- **The call log:** `Content::Call { video, status, duration, group, participants: Option<u32> }` (`model.rs` 927);
  a call joined through a link is filed under `model::CALL_LINK_CHAT` (954, `worker/calls.rs` 1058, 1172), a
  several-person call under its creator's chat with `group: true`. A link entry is filed with `group: true` too, and
  `CALL_LINK_CHAT` has no `@`, so `ChatKind::from_id` reads it as `Direct`. `participants` counts the account only
  when it was on the call (`worker/calls.rs` 1163-1166).
- **No community flag:** the core's chat has `read_only` (an announcement group the account cannot post in, `model.rs`
  295) and `left`, and nothing that marks a community's announcements group. For a member who is not an admin such a
  group is `read_only`, so the buttons hide; an admin can post there, so the core reads it as an ordinary group and
  the buttons show. The owner accepted this rather than a second fork change (plan question 8).
- **Group info:** the core asks WhatsApp for a group's members and settings when the group's chat opens
  (`worker.rs` 10654, `request_group_info`) and when the group is first seen (4102, 6796); item 22's
  `GroupDetails.settingsKnown` turns true once that answer has arrived. No public command asks for it.
- **WhatsApp's limit:** WhatsApp's own pages give 32 people for group voice and video calls
  ([WhatsApp blog](https://blog.whatsapp.com/improved-calling-on-whatsapp)), the owner included. The build session
  checks the page again and records the number in `build.md`; `GROUP_CALL_LIMIT = 32` in `GroupCallStarter.kt`
  follows it.

### Fork requirement

One fork pull request on `Mrunal-Shah7/zapfast`, branch `android-core`, made by the owner from their computer
(CLAUDE.md), rebased on item 25's two and item 26's one and going in after them. This repository moves its submodule
pointer once, in the bridge pull request, after it has merged. Desktop behaviour stays unchanged: the desktop never
sends the command and its default stays on.

Touches `calls.rs`, `backend.rs`, `backend/worker.rs`'s command dispatch and `backend/worker/calls.rs`'s
`call_signaling`, and the doc comments that name the constant (`backend.rs` 1643, `worker.rs` 1850, `demo.rs` 2722,
`app/calls.rs` 558, `ui/conversation.rs` 5485). The switch has three levels (owner, plan question 7): off, voice
only, and voice and video, so a group video call rings on the phone alone until slice C ships.

1. **`calls.rs`:** `GROUP_CALLS_ENABLED` goes. In its place `pub enum GroupCalls { Off, Voice, VoiceAndVideo }` and
   `static GROUP_CALLS: AtomicU8`, starting at `VoiceAndVideo` in the desktop build and `Off` in the core build,
   documented with the old constant's text and "the app sets it with `Command::SetGroupCalls`";
   `pub fn set_group_calls(level: GroupCalls)` stores it (`Ordering::Relaxed`, read on the worker thread);
   `pub fn group_calls() -> GroupCalls` reads the test override first, then the static; `group_calls_enabled()`
   stays, as `group_calls() != Off`, so every current reader, the desktop UI's included, is unchanged.
   `override_group_calls` keeps its `bool` (true is `VoiceAndVideo`) and gains a twin, `override_group_calls_level`.
2. **`backend.rs`:** `Command::SetGroupCalls(GroupCalls)`, documented as "sets group calls from the next call; a
   call ringing or up is not touched".
3. **`backend/worker.rs`:** the dispatch calls `calls::set_group_calls(level)` and logs "group calls off", "group
   calls voice" or "group calls voice and video", nothing more.
4. **`backend/worker/calls.rs`, `call_signaling`:** besides the switch-off rule (776), a group offer that is a video
   offer goes to `ring_on_phone_only` when the level is `Voice` (reason word `group_video`). `start_call` and
   `join_call_link` read `group_calls_enabled()` as now; the app never sends a group video start or a video link at
   `Voice` ("Call links", "Starting").
5. **Tests** (`--no-default-features --features core`):
   - `group_calls_start_off_in_core_and_on_in_desktop` (the default per feature, each under its own feature);
   - `each_level_turns_each_reader`: at `Off` a group `StartCall` gives `not_placed()`, `JoinCallLink` gives
     `CALL_LINKS_OFF` and a group offer rings on the phone only; at `Voice` the first two go through, a group voice
     offer rings here and a group video offer rings on the phone only; at `VoiceAndVideo` both ring here;
   - `a_call_ringing_or_up_is_kept_when_the_switch_changes` (a group call ringing, then off, then answered; one up,
     then off, still up);
   - `the_test_override_still_wins`.
   The static is process-wide and cargo runs tests on parallel threads, so the new tests set the level only through
   the per-thread overrides; the one test that must call `set_group_calls` (the first, for the default) runs in its
   own integration test binary (`tests/group_calls_level.rs`), so no other test sees it change. The existing group
   call tests keep `override_group_calls`.
6. **Checks:** `cargo clippy` and `cargo test` for both feature sets, as the fork's CI does.

### Bridge contract (`rust/zapfast-ffi/src/`)

- **`api.rs`:**
  - `enum FfiGroupCalls { Off, Voice, VoiceAndVideo }`, mapped one to one to the core's `GroupCalls`;
  - `CoreConfig` gains `group_calls: FfiGroupCalls` with `#[uniffi(default = Off)]`, so the Kotlin constructor
    calls that name its fields keep compiling (`LostKeyTest.kt`, `SmokeTest.kt`, `StopTest.kt` in
    `android/core/bridge/src/androidTest/` build it by position; they are edited to pass `FfiGroupCalls.OFF` where
    the default does not reach them);
  - `FfiCommand::SetGroupCalls { level: FfiGroupCalls }`; `JoinCallLink { token: String, video: bool, generation:
    u64 }`;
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
  - `send` calls `set_group_calls` at once for `SetGroupCalls`, then sends it on through `map::command` as every
    command goes (`map::command` gains the arm, so its match stays exhaustive and `debug_assert!(map::exposed(..))`
    holds), so the worker logs it; with no core running, `SetGroupCalls` is stored for the next `spawn` and sends
    nothing, so no "The core is not running" error reaches `errors`;
  - `JoinCallLink` makes a cancel flag as item 25's `StartCall` does, kept in `call_cancels` under its generation;
    item 25's `CancelCall` then cancels a join as it cancels a start;
  - the event pump holds one flag, `group_refused`. An `Event::Error` whose text equals
    `zapfast::calls::GROUP_CALLS_NOT_ENABLED` (the constant itself, so a change of the core's words changes both)
    sets it and is not passed on. The next `Event::Call` of any kind clears it; if that update's phase is `Failed`
    and its `group` is some, it is mapped with `group_not_enabled = true`. So a 427 whose `Failed` update the core
    held back (privacy recovery drops `Event::Call` but not `Event::Error`, `worker.rs` 2153-2182) marks nothing
    later.
  - An `Event::Error` equal to `zapfast::calls::CALL_LINKS_OFF` is dropped: the app checks the switch before it
    sends a join.
  - The core's other call errors pass on as `FfiEvent::Error`. In the app only `LinkViewModel` reads
    `RealCoreBridge.errors` (checked at the 047 plan's writing with a search for `.errors` under `android/`), so no
    call screen shows them.
- **`map.rs`:**
  - `call()` maps `group` to `FfiRoster`: `caller` and each participant as they are; `link` from `group.link`;
    `several` is `!link` and the update's chat is a person's (`ChatKind::from_id` is `Direct`);
  - `CallLog` entries: `link` is the message's chat equal to `zapfast::model::CALL_LINK_CHAT`; `several` is `group`,
    not `link`, and a person's chat, as for a live call; `people` is `participants`;
  - `SetGroupCalls` and `JoinCallLink` are listed in `exposed()`.
- **Slice C:** group video needs each person's latest picture, not one latest picture for the call. TRD §7.10 gives
  remote video as one polled triple buffer (`call_latest_remote_frame()`). Slice C keeps one latest-frame buffer
  per sender, keyed by the core's `CallVideo.from`, at most `MAX_REMOTE_STREAMS = 16`, dropped when the person
  leaves the roster; `call_latest_remote_frame_from(chat)` reads one, and `call_remote_frame_senders()` lists the
  senders with a frame and its arrival time. A 1:1 call keeps item 26's single buffer. If item 26's plan already
  delivers frames per sender, slice C uses its shape and names instead (plan question 4).
- **`logging.rs`:** `scrubbed` also masks the part after `call.whatsapp.com/<kind>/` as `<token>`.
- **Tests (`tests.rs`):** the tests that start a core or send `SetGroupCalls` change the core's process-wide level,
  so they take one `static GROUP_CALLS_LOCK: Mutex<()>` and set the level back to `Off` before they let it go.
  `core_config_sets_group_calls_before_start`, `set_group_calls_reaches_the_core_at_once`,
  `set_group_calls_with_no_core_waits_for_spawn`,
  `join_call_link_maps_and_cancels_by_generation`, `roster_maps_caller_people_link_and_several`,
  `the_427_error_marks_the_next_failed_group_update_only`, `the_427_flag_clears_on_the_next_call_update`,
  `call_links_off_error_is_dropped`,
  `other_call_errors_pass_as_errors`, `call_log_maps_link_several_and_people`, `debug_hides_rosters_and_tokens`,
  `scrubber_masks_call_link_tokens`; slice C: `remote_frames_are_kept_per_sender`, `a_seventeenth_sender_is_not_kept`,
  `a_sender_who_leaves_is_dropped`.

### Modules

- **`:core:model`:** the roster types and the group fields on item 25's types.
- **`:core:bridge`:** the commands, `GroupCallsAtStart` (the level the launcher reads) and the mapping.
- **`:core:data`:** the group call rules under `data/calls/group/`, the group switch's store, the level that reaches
  the core, and the call link target in item 15's link router.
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
| `bridge/CoreBridge.kt`, `bridge/RealCoreBridge.kt`, `bridge/CallMappers.kt` (item 25) | edited: `fun setGroupCalls(level: GroupCallsLevel)`, `fun joinCallLink(token: String, video: Boolean, generation: Long)`; the roster and entry fields mapped |
| `bridge/CoreLauncher.kt` | edited: `AndroidCoreLauncher` takes `GroupCallsAtStart` and sets `CoreConfig.groupCalls` from it |
| `bridge/GroupCallsAtStart.kt` | new: `fun interface GroupCallsAtStart { fun level(): GroupCallsLevel }` |
| `bridge/BridgeModule.kt` | edited: binds `GroupCallsAtStart` to `{ GroupCallsLevel.Off }` in the bridge pull request, so the launcher has a binding before the data pull request; the data pull request moves the binding to `CallsModule` |
| `android/core/bridge/src/androidTest/.../LostKeyTest.kt`, `SmokeTest.kt`, `StopTest.kt` | edited: pass `FfiGroupCalls.OFF` where they build `CoreConfig` by position |
| `testing/FakeCoreBridge.kt` (item 25) | edited: `emitCall` takes a roster; `groupCalls` records each `setGroupCalls`; `joinedLinks` records each join; a scripted 427 |
| `testing/FakeRosters.kt` | new: the spec's "fake core" list: rosters that grow and shrink, rung people joining, no caller, several-person, a link joined and refused, 17 cameras on, per-person frame times |
| `data/calls/group/GroupCallSettings.kt`, `GroupCallsLevelSender.kt`, `GroupCallsWired.kt`, `GroupVideoReady.kt` | new: "The group switch" |
| `data/calls/group/GroupCallRules.kt` | new: "Where the buttons show" |
| `data/calls/group/GroupCallStarter.kt` | new: "Starting" |
| `data/calls/group/GroupCallState.kt` | new: "The group call's state" |
| `data/calls/group/GroupNoAnswer.kt` | new: "No answer" |
| `data/calls/group/CallLinks.kt` | new: "Call links" |
| `data/calls/group/GroupVideo.kt` | new: "Pictures, stalls and Voice only" |
| `data/calls/group/PeopleAnnouncements.kt` | new: "TalkBack announcements" |
| `data/calls/CallRepository.kt`, `CallEnds.kt`, `PhoneOnlyCalls.kt`, `MissedCalls.kt`, `CallLogRepository.kt`, `CallsLifecycle.kt`, `CallsModule.kt` (item 25) | edited: "Item 25's classes" |
| `data/link/LinkRouter.kt` and the file that holds item 15's `LinkOpen` (item 15) | edited: "Call links" |
| `android/core/data/src/main/res/values/strings.xml` | edited: "Words" (every new string, the tile's too) |
| `notify/calls/CallNotifications.kt`, `CallIntents.kt` (item 25) | edited: "Notifications" |
| `service/calls/TelecomCalls.kt`, `CallService.kt`, `ServiceCallIntents.kt` (item 25) | edited: "Telecom and the service" |
| `service/ConnectionService.kt`, `service/ConnectionNotifications.kt`, `service/ConnectionRunning.kt` (new) | edited and new: "The Quick Settings tile" (`openApp`) |
| `service/tile/TileState.kt`, `ConnectionTileService.kt`, `TileRequest.kt` | new: "The Quick Settings tile" (not registered) |
| `docs/system-review/03-conversation-and-messaging.md`, `05-chat-info-groups-and-contacts.md`, `06-calls.md`, `08-notifications-and-system.md`, `09-settings-privacy-and-security.md`, `10-platform.md` | edited: the new files, the fork change, the planned-changes rows |
| `TRD.md` | edited: "Document edits" |
| `CLAUDE.md` | edited: the test counts |
| `docs/changes/047-group-calls-and-tile/build.md`, `docs/handover.md`, `docs/triage.md` | new and edited, as every build does |

Migrations: none. One new DataStore file (`group_calls.pb`) starts empty, read as on. Item 22's `GroupRepository`
needs nothing new: the members and `settingsKnown` come on `ChatSummary.group` ("Where the buttons show").

### Model (`model/Calls.kt`)

- `data class RosterPerson(chat: ChatId, joined: Boolean, video: Boolean)`.
- `data class Roster(caller: ChatId?, people: List<RosterPerson>, link: Boolean, several: Boolean)`, with `joined`
  (the joined people in roster order), `rung` (the others) and `cameras` (joined with `video`).
- `enum class GroupCallsLevel { Off, Voice, VoiceAndVideo }`, the core's three levels.
- `LiveCall` gains `roster: Roster? = null` and `groupNotEnabled: Boolean = false`; item 25's `group` constructor
  parameter is removed and becomes a property, `roster != null`, so every item 25 call site and fixture that passed
  `group =` is edited to pass a roster.
- `CallSession` (item 25) gains `startedHere: Boolean = false`, set by `placeGroup` and `joinLink`, and
  `askedCount: Int? = null`, the question's count, set by `placeGroup`.
- `CallEntry` gains `link: Boolean = false`, `several: Boolean = false`, `people: Int? = null`.
- Every `toString` prints counts only: `Roster(joined=4, rung=2, cameras=1, link=false, several=false)` (AC-25).

### The group switch (`GroupCallSettings.kt`, `GroupCallsLevelSender.kt`; slice A)

The owner's choice is stored on its own; what reaches the core is a level worked out from it, so part 1 can keep the
core at `Off` and slice C can move from `Voice` to `VoiceAndVideo` without touching the store.

- **`fun interface GroupCallsWired { fun wired(): Boolean }`:** bound in `CallsModule` to `{ false }` in part 1;
  part 2's build binds it to `{ true }` with the screens. While it answers `false` the core gets `Off` whatever the
  switch says, so group offers keep ringing on the phone alone and item 25's 1:1 screens never see a group call.
- **`fun interface GroupVideoReady { fun ready(): Boolean }`:** bound in `CallsModule` to `{ false }`; part 2's build
  binds it to `{ true }` once AC-5's hands-on run has passed on both phones ("Pictures, stalls and Voice only"). Every
  reader takes it injected, so tests run both answers.
- **`@Singleton class GroupCallSettings @Inject constructor(@ApplicationContext context, @ApplicationScope scope)`:**
  a `DataStore<Boolean>` in `group_calls.pb`, with the serializer and corrupt-file handling of
  `DataStoreLinkedStore` (a corrupt file reads as the default); default `true`; `val on: StateFlow<Boolean>`;
  `suspend fun set(on: Boolean)` stores it.
- **`@Singleton class GroupCallsLevelSender @Inject constructor(settings, wired: GroupCallsWired, videoReady:
  GroupVideoReady, bridge: dagger.Lazy<CoreBridge>, @ApplicationScope scope)`:**
  - `fun level(on: Boolean): GroupCallsLevel`: `Off` when not wired or the switch is off; `Voice` when video is not
    ready; `VoiceAndVideo` otherwise.
  - It implements `GroupCallsAtStart`: `level()` answers from a `@Volatile` field, filled on its first call by
    reading the store once with `runBlocking(Dispatchers.IO)`; the launcher calls it on the lifecycle dispatcher,
    never the main thread. So every core start carries the level in `CoreConfig`, before the core connects (AC-2).
  - It collects `settings.on`: on each change it writes the field first, then calls `bridge.get().setGroupCalls`
    with the new level, so a core restart after a change carries the new value.
  - `dagger.Lazy<CoreBridge>` breaks the loop `RealCoreBridge` → `CoreLauncher` → `GroupCallsAtStart` →
    `CoreBridge`; the bridge is first asked for on a change, never while it is being built.
- **Unlink:** item 25's `CallsLifecycle` calls `settings.set(true)` on `Running(Unlinked)` and on `LoggedOut`, the
  two states it already acts on (spec "Stored").
- **Changing it** sends `SetGroupCalls` only; a session that is live or ringing is not touched (spec, from the next
  call).
- Test: `GroupCallSettingsTest` (default on; set off and on; kept across a new instance; a corrupt file reads on);
  `GroupCallsLevelSenderTest` (each row of `level`; not wired gives `Off` with the switch on; each change writes the
  field before it sends; the start value read once and not on the main thread; reset on unlink and on log out).

### Where the buttons show (`GroupCallRules.kt`, slice B)

`fun groupCallButtons(chat: ChatSummary, switchOn: Boolean, videoReady: Boolean, ownIds: Set<ChatId>):
GroupButtons` with `GroupButtons(voice: Boolean, video: Boolean)`. The caller passes `GroupCallSettings.on`,
`GroupVideoReady.ready()` and `CoreBridge.ownIds`.

- **None** when `chat.kind` is not `Group`, the switch is off, `chat.left`, `chat.readOnly` (an announcement group
  the owner cannot post in; a community's announcements group for a member who is not an admin, "What the fork
  already does"), or the member list is loaded and, without the owner's ids, empty. "Loaded" is item 22's
  `chat.group?.settingsKnown == true`; the core asks for it when the group's chat opens, so in the top bar and in
  Group info it is usually loaded already. Until it is, the buttons show.
- **`video`** only when `videoReady`.
- **Not connected:** the buttons still show; the tap gives item 25's `NotConnected` (spec "Not connected").
- Test: `GroupCallRulesTest` (each row; a 1:1 chat; not loaded shows them; loaded and empty hides them; video only
  when ready).

### Starting (`GroupCallStarter.kt`, slice B)

`@Singleton class GroupCallStarter @Inject constructor(calls: CallRepository, chats: ChatRepository, names,
settings: GroupCallSettings, videoReady: GroupVideoReady, bridge: CoreBridge, clock: Clock)`, with
`const val GROUP_CALL_LIMIT = 32` in the same file. `chats` is the app's `ChatRepository` (the chat's
`ChatSummary` flow); `names` is the same names source item 25's `DefaultCallRepository` takes.

- **`suspend fun ask(chat: ChatId, video: Boolean): GroupQuestion`** builds the dialog's content, sending nothing:
  - checks first, in this order: the switch off or `video` with video not ready gives `GroupQuestion.NoButton`;
    item 25's `CallUp`, then `NotConnected`, give `GroupQuestion.Refused(PlaceResult)`;
  - the members are `ChatSummary.members` without the owner's ids, once `group.settingsKnown` is true; until then it
    waits on the chat's flow up to 10 seconds (plan question 2); the core has already asked when the chat opened,
    and for a call back from the Calls tab or a notification, where the chat may not be open, the wait may end
    with nothing;
  - `GroupQuestion.Ask(name: String, members: Int?, video: Boolean)`, `members == null` when still unknown, which the
    dialog shows as "This rings everyone in the group.";
  - `GroupQuestion.TooBig(limit = GROUP_CALL_LIMIT)` when members + 1 > 32.
  The count is the one at this moment; the dialog keeps it while open (spec "Rules and edge cases").
- **`fun call(chat: ChatId, video: Boolean, askedCount: Int?): PlaceResult`**, once the owner taps Call in the
  dialog: item 25's `CallRepository.placeGroup` ("Item 25's classes"). A second `call` while the session is live
  answers `CallUp`, so two taps start one call.
- **`suspend fun callBack(chat: ChatId, video: Boolean): GroupQuestion`:** the same as `ask`; the Calls tab calls it
  with the row's chat and `video`, and part 2's `MainActivity` calls it when opened with
  `destination=group_call_question`, `chat` and `video` (the missed notification's Call back, "Notifications").
  Several-person and link entries have no call back (spec "The Calls tab").
- Test: `GroupCallStarterTest` (counts 1, 6 and 40; the 32 rule at 31 and 32 members; members loaded late and not at
  all; the count kept while the members change; Cancel sends nothing; two `call`s start one; the order of the
  checks; call back from a row and from the notification's extras).

### The group call's state (`GroupCallState.kt`, slices A and C)

A pure function, so part 2's screens, the ongoing notification and TalkBack read the same words:

`fun groupCallState(session: CallSession, people: (ChatId) -> CallWho, firstRung: Map<ChatId, Long>, now: Long):
GroupCallView`

- `people` gives a roster person's name, first name and photo by item 21's rule (F-CON-1), "Unknown" for a privacy
  id with no name; `CallRepository` passes it, built from the same names and photos it uses for `CallWho`.
- `firstRung` is when each person was first seen rung in this call; `CallRepository` keeps it per session from the
  roster updates and clears it when the session ends.
- `GroupCallView(title: String, caller: String?, state: GroupStateLine, people: List<PersonChip>, inCall:
  List<PersonRow>, ringingAvatars: List<CallWho>, ringingCount: Int, ongoingText: String, locked: Boolean)`, with
  `GroupStateLine` one of `Calling`, `Joining`, `Ringing(count)`, `Connecting`, `InCall(count, sinceMs)`, `OnHold`,
  `IncomingVoice`, `IncomingVideo`, each mapped to the "Words" strings by part 2 and by the notification builder;
  `PersonChip(who: CallWho, ringing: Boolean)`; `PersonRow(who: CallWho, you: Boolean, ringing: Boolean)`.

The rules:

- **Title:** the group's name; a several-person call "Maya and 3 others" (the caller's first name, then the roster's
  other people counted, `call_several_title` plural); when a several-person call has no caller, the first joined
  person's first name, or "Group call" with nobody joined; a link call "Call link"; a locked group "Locked chat".
- **Caller line,** for an incoming ring only: "Maya is calling" from `roster.caller`, or "Group call" when it is
  `null`.
- **State line:**
  - started here, before the call server took it: "Calling…". That is `Placing`, or `Dialing` while the roster has no
    one but the owner (`place_group`'s first update; `group_started` adds the people rung, "What the fork already
    does");
  - started here, once the roster lists people rung: "Ringing N people…", N the rung people not yet dropped
    ("People row" below);
  - a link session (`roster.link`), from `Placing` through `Connecting` until the core's `Accepted`: "Joining…",
    waiting room included;
  - `Connecting` and `Accepted` otherwise: "Connecting…";
  - `Active`: "4 in call · 12:04" (joined people + the owner, then item 25's length words);
  - held: "On hold";
  - an incoming ring: "Group voice call" or "Group video call".
- **People row:** joined people in roster order, then rung ones flagged `ringing`. Someone rung more than 2 minutes
  ago (`now - firstRung[chat] > 120 s`) and not joined is left out, of the row, the sheet and the "Ringing N" count
  (plan question 1). A locked group gives no chips, only the count.
- **"In this call":** "You", then joined people, then rung people; a locked group "You" and the count.
- **Ringing avatars,** for an incoming ring: up to three joined people and "3 in call" (the owner not counted); none
  when nobody has joined.
- **Ongoing notification text:** "Family · 4 in call", or "Locked chat · 4 in call".
- Test: `GroupCallStateTest` (each phase started here, rung and through a link, the link's waiting room; `Dialing`
  before and after the roster arrives; caller and none; several-person with and without a caller; locked; 1, 4, 12
  and 40 people; privacy ids; rung people dropped after 2 minutes, from the count too; the counts with and without
  the owner).

### No answer (`GroupNoAnswer.kt`, slice A)

`class GroupNoAnswer(scope: CoroutineScope, clock: Clock, onNoAnswer: () -> Unit, onNotTaken: () -> Unit)`, made
by `DefaultCallRepository` for each group session started here (not for a link join or an incoming call), on its
main-dispatcher scope; `CallRepository` feeds it every update for the session and `cancel()`s it when the session
ends.

- **No answer:** starts when the roster first lists people rung (the call server took the call, "The group call's
  state"). After 2 minutes with no one joined, it calls `onNoAnswer` once; `CallRepository` then sends `HangupCall`.
  The core's `hangup` records `NoAnswer` for an outgoing call that never connected, and item 25's `CallEnds` shows
  "No answer". Someone joining cancels it.
- **Not taken:** from the core's first update for the generation, if the call still reads "Calling…" (no one rung
  yet) 30 seconds after `placeGroup`, it calls `onNotTaken` once; `CallRepository` sends `CancelCall` then
  `HangupCall` and ends the session with item 25's `CallEnd.CouldNotConnect`, its words shown as for a 1:1 call that
  could not connect. Item 25's own 15-second rule, for a core that never sends a first update, is unchanged for
  every call.
- Test: `GroupNoAnswerTest` (virtual time: 1:59 nothing, 2:00 one call; someone joins at 1:30; ended before; still
  "Calling…" at 29 s nothing and at 30 s one `onNotTaken`; the roster arriving at 10 s starts the 2 minutes from
  there). `CallRepositoryTest.groupNoAnswer` and `groupNotTaken` check what each callback sends and shows, and that a
  link join and an incoming call get no timer.

### Call links (`CallLinks.kt`, slice D; video links in slice C)

- **`fun parseCallLink(link: String): CallLink?`:** `https://call.whatsapp.com/voice/<token>`, `/audio/<token>`
  (voice) or `/video/<token>` (video), the token the last path part, letters, digits, `-` and `_` only, 1 to 64
  characters. One trailing slash is stripped; a query or a fragment is dropped before the check; `http`, another
  host, another first part or more path parts give `null`, and item 15 handles the link as a web link.
  `CallLink(token, video)` with `toString() = "CallLink(video=…)"`.
- **Item 15's router:** `LinkRouter.open(link)` calls `parseCallLink` first, before `LinkParser.target`; a call link
  sets item 15's `state` to a new `LinkOpen.CallLink(link: CallLink)`, which part 2's shell turns into the call link
  sheet. Item 15's step 1 still applies: with no account linked nothing happens.
- **`fun linkQuestion(link): LinkQuestion`,** checked in this order: `SwitchOff` (the snackbar with Settings);
  `VideoNotReady` ("Open this video call link on your phone", a video link while `GroupVideoReady` is false);
  `CallUp` (item 25's words); `Ask(video)`.
- **`fun join(link): PlaceResult`,** once the owner taps Join: `CallRepository.joinLink`.
- Test: `CallLinksTest` (each kind; bad tokens; a trailing slash, a query and a fragment; http; another host; the
  four questions in order, the switch off with a call up included); `LinkRouterTest` gains a call link and a call
  link with no account linked.

### Pictures, stalls and Voice only (`GroupVideo.kt`, slice C)

- **When group video ships:** `GroupVideoReady` (the "The group switch" binding) answers `false` until part 2's
  build, which binds it to `true` once AC-5's hands-on run has passed on both phones. That is the one rule; every
  other place in this plan points here. Its readers: the buttons, `GroupCallStarter`, `CallLinks`, the level sent to
  the core, `MissedCalls` and `CallLogRepository`.
- **`class GroupVideoState(clock: Clock)`,** one per group session, fed the roster and the per-sender frame times
  ("Bridge contract", slice C):
  - `fun tiles(roster: Roster): List<Tile>` with `Tile(chat: ChatId, picture: Boolean, paused: Boolean)`;
  - `picture` when the person's `video` is on, they are among the first 16 with video in roster order, and Voice only
    is off;
  - `paused` when `picture` and no frame for `STALL_AFTER = 2 s`. The 2 seconds run from the person's last frame, or,
    for someone with `video` on and no frame yet, from the moment their `video` turned on.
- **The chip:**
  - `choppy` turns on when `CHOPPY_PEOPLE = 3` different people have each been `paused` at least once within the last
    `CHOPPY_WINDOW = 60 s`, and off when that stops being true;
  - `voiceOnly` is set by the chip's Voice only and cleared by Show video, for this session only. It hides pictures
    and sends nothing (the owner's camera stays as set, spec question 10).
- **Grid layout,** part 2 draws it: `fun gridShape(count: Int, landscape: Boolean): GridShape` with
  `GridShape(columns: Int, visibleRows: Int, scrolls: Boolean)`, columns first:

  | People with a tile | Portrait | Landscape |
  |---|---|---|
  | 1 | 1 × 1 | 1 × 1 |
  | 2 | 1 × 2 | 2 × 1 |
  | 3 or 4 | 2 × 2 | 2 × 2 |
  | 5 or 6 | 2 × 3 | 2 × 3 |
  | 7 or more | 2 × 3 visible (6 tiles), scrolls | 2 × 3 visible, scrolls |

  Only two people change with the orientation (spec "The grid").

- **Picture-in-picture source,** part 2 shows it: the one person with `picture` when exactly one; otherwise the
  group's photo and the count; no pictures at all → item 26's return bar.
- **The owner's camera:** every group session starts with the camera off (AC-5):
  - `placeGroup` and `joinLink` send item 26's `StartCall` and `JoinCallLink` with the camera off and never send
    `SetCallCamera(true)`;
  - `answer` on a group session skips item 26's camera-on step: item 26's `answer()` turns the camera on for a
    video call (spec 042), so `CallRepository.answer` passes `camera = false` for a group session, through the
    parameter item 26's plan gives `answer`, or, if it gives none, a `group` branch in it;
  - only the camera button turns it on.
- Test: `GroupVideoTest` (virtual time: a picture paused at 2.0 s and back on the next frame; video on with no frame
  paused at 2.0 s; three people within a minute and two people; the chip off again after 61 s; Voice only and Show
  video; the 17th camera shows an avatar and is not paused; the grid table; the picture-in-picture source);
  `CallRepositoryTest.noCameraCommandFromStartAnswerOrJoin`.

### TalkBack announcements (`PeopleAnnouncements.kt`, slice A)

`class PeopleAnnouncements(clock: Clock, people: (ChatId) -> CallWho)`, one per group session, owned by part 2's
call screen view model; `fun next(roster: Roster, locked: Boolean): String?` gives the line to announce now, or
`null`.

- It compares each roster with the last: who joined, who left.
- **Pacing:** at most one line every 5 seconds. Changes that come within those 5 seconds of the last line wait, and
  go out together as one line when the 5 seconds are up.
- **Lines:** one person: "Sam joined" or "Sam left"; several the same way: "2 people joined", "2 people left";
  both ways in one line: "Sam joined, Ade left", or "2 people joined, 1 left" with more than one name.
- **A locked group:** no names; the count line only ("4 in call") when the count changes.
- **The people row's description:** "4 in call: Maya, Sam, Ade. Ringing: Lin. Double-tap to see everyone."
- Part 2 sends the lines as polite announcements.
- Test: `PeopleAnnouncementsTest` (one change; three in 5 seconds merged; a join and a leave together; locked; the
  row's words).

### Item 25's classes

- **`CallRepository`:**
  - `fun placeGroup(chat: ChatId, video: Boolean, askedCount: Int?): PlaceResult`. Checks in order: `NoButton` when
    the switch is off, the chat is not a group, or `video` while `GroupVideoReady` is false; then item 25's
    `CallUp`, then `NotConnected`. Then a generation, a session at `Placing` with an empty roster, `startedHere`
    and `askedCount`, `AppSound.claim`, and item 26's `StartCall { chat, video, generation }` with the camera off.
  - `fun joinLink(link: CallLink): PlaceResult`: the same checks (a video link needs `GroupVideoReady`), then
    `JoinCallLink`.
  - **Refusals the core sends untyped:** the fork's `start_group_call` and `join_call_link` send no
    `Event::CallRefused` (item 25's covers `start_call` only), so the app's own checks above are the source for
    `CallUp` and `NotConnected`. When the core refuses anyway (a call started on the desktop in the same second),
    the owner sees item 25's `CouldNotConnect`. Accepted.
  - `end()` before the call server answered, or while a link is joining, sends `CancelCall` then `HangupCall`, as
    item 25's `end()` does; Leave is `end()`.
  - `decline()` on a group ring sends `DeclineCall` as for 1:1; the session ends `Declined`.
  - **The 427:** a `Failed` update with `groupNotEnabled` sends `PlaceResult.GroupCallsNotEnabled` on `placeErrors`
    (the spec's words), clears the session with no end words, and ignores the rest of that generation. Any other
    `Failed` group start sends item 25's `CouldNotConnect`; a failed link join sends `PlaceResult.LinkFailed`.
  - **"You left":** a group session the owner ended with `end()` after it was active shows `CallEnd.YouLeft` (a new
    value in item 25's `CallEnds.kt`) for 2 seconds; `group_call_ended` gives item 25's `CallEnded`.
  - **Answered elsewhere:** an incoming group ring that ends because the owner's phone answered it ends with item
    25's `AnsweredElsewhere`, as for 1:1.
  - **Lost connection:** a group call's `Failed` with the connection down ends with item 25's `ConnectionLost`.
  - **No core:** `placeGroup` and `joinLink` with the core stopped answer item 25's `NotConnected` and send nothing.
  - **Locked groups:** `CallWho` for the group chat, as item 25 does for a person (`bridge.known` with `locked`); a
    several-person call uses the creator's chat; a link call is never locked.
  - **The owner removed from the group:** nothing ends the session; `GroupCallRules` hides the buttons after, once
    item 22's `ChatSummary.left` turns true (spec "Rules and edge cases", assumed WhatsApp's rule; see "Risks").
  - It keeps `firstRung` per session for `groupCallState` and makes the session's `GroupNoAnswer`.
- **`PhoneOnlyCalls`:** nothing new. Before slice C the core itself sends a group video offer to the phone-only path
  (the `Voice` level, "Fork requirement" step 4), so item 25's `PhoneOnlyCalls` shows it from `bridge.phoneOnly`
  as it shows a 1:1 video offer, with "Group video call · answer on your phone". With the switch off the core sends
  every group offer there.
- **`MissedCalls`:** a group's `MissedNotice` gains `caller: ChatId?` (`roster.caller` at the end) beside item 25's
  `video` and `group`; its Call back opens `MainActivity` with `destination=group_call_question` ("Notifications"),
  and shows only when the switch is on and, for video, `GroupVideoReady`.
- **`CallLogRepository`:** rows gain `link`, `several` and `people`; a group row's call back is video only when
  `GroupVideoReady`, none with the switch off; several-person and link rows have no call back; a link row's tap does
  nothing; a row whose group chat is `locked` is left out of the tab, as item 25 leaves out a locked person's rows
  (spec AC-4).
- **`CallsLifecycle`:** resets the switch on unlink and log out ("The group switch").
- **`CallsModule`:** binds `GroupCallsAtStart` → `GroupCallsLevelSender` (moved from `BridgeModule`),
  `GroupCallsWired` → `{ false }` and `GroupVideoReady` → `{ false }`, and starts `GroupCallsLevelSender`'s
  collector with the other call classes.
- Test: `CallRepositoryTest` gains `placeGroup` (each check in order; the session's fields; the camera off),
  `joinLink`, `leaveWhileJoining`, `linkFailed`, `group427`, `groupOtherRefusal`, `groupCallUp`, `groupDecline`,
  `groupAnsweredElsewhere`, `groupConnectionLost`, `coreNotRunning`, `youLeft`, `groupCallEnded`, `lockedGroup`,
  `removedFromGroup` (the session goes on; the buttons hide once `left` is true), `firstRungKept`, `groupNoAnswer`,
  `groupNotTaken`; `PhoneOnlyCallsTest.groupVideoOffer`; `MissedCallsTest` gains `groupMissed`, `groupTexts`,
  `onePerGroup`, `lockedGroup`, `callBackHiddenWithTheSwitchOff`; `CallLogRepositoryTest` gains `groupRows`,
  `severalPersonRows`, `linkRows`, `groupRowsWithTheSwitchOff`, `videoRowBeforeSliceC`, `lockedGroupLeftOut`;
  `CallsLifecycleTest` gains `resetsTheSwitchOnUnlinkAndLogOut`.

### Notifications (`CallNotifications.kt`, `CallIntents.kt`)

The new strings are in `:core:data`'s `strings.xml` with item 25's call strings ("Words" gives each text).

- **Ringing** (a group): `CallStyle.forIncomingCall` with a `Person` named for the group (or "Locked chat" with the
  `lock` icon), the text `call_group_caller` ("Maya is calling") or `call_group_no_caller` ("Group call"), and the
  sub-text `call_group_voice_experimental` ("Group voice call · Experimental") or `call_group_video_experimental`
  ("Group video call · Experimental"). Answer and Decline only, no reply actions (spec question 1).
- **Ongoing:** `groupCallState`'s `ongoingText` ("Family · 4 in call").
- **Missed:** `call_missed_group_voice` ("Missed group voice call from Maya"), `call_missed_group_video` ("Missed group
  video call from Maya"), and `call_missed_group_voice_no_caller` / `call_missed_group_video_no_caller` without a
  caller. More than one from the same group: `call_missed_group_count` plural ("3 missed group calls"), as item 25
  counts a person's. Call back and Message; a locked group "Missed call" with no name and no Call back, as item 25
  does for a locked person.
- **`CallIntents`** gains `groupCallBack(chat: ChatId, video: Boolean): PendingIntent`, a `MainActivity` launch with
  `destination=group_call_question`, the chat and `video` as extras, `FLAG_IMMUTABLE`; part 2's shell reads it and
  shows `GroupCallStarter.callBack`'s question.
- Test: `CallNotificationsTest` gains the group builds (each text, the count, locked, no reply actions, Call back
  hidden with the switch off and, for video, before `GroupVideoReady`).

### Telecom and the service (`TelecomCalls.kt`, `CallService.kt`, `ServiceCallIntents.kt`)

- **`TelecomCalls`:** a group session's `displayName` is `groupCallState`'s `title` ("Family", "Maya and 3 others",
  "Call link" or "Locked chat"); `CALL_TYPE_VIDEO_CALL` for a video call (item 26's), audio otherwise; the disconnect
  table as item 25's, with `YouLeft` as `LOCAL`.
- **`CallService`:** the ongoing text as above; nothing else changes.
- **`ServiceCallIntents`:** `groupCallBack` as above.
- Test: `TelecomCallsTest` and `CallServiceTest` gain a group session each.

### The Quick Settings tile (`service/tile/`, `ConnectionRunning.kt`; slice E)

- **What the tile may not do:** binding the tile must not start the connection. Today `ZapFastApplication.onCreate`
  only calls `foreground.observe()` (app/…/ZapFastApplication.kt line 24), which starts nothing; this change keeps
  it that way, and `ConnectionTileServiceTest` checks it.
- **`ConnectionRunning`** (`@Singleton`, `:service`): `val running: StateFlow<Boolean>`; `ConnectionService` sets it
  `true` once it is in the foreground (`onStartCommand`, after `startInForeground` answers true) and `false` in
  `onDestroy`. In a process started only for the tile it is `false`.
- **`fun tileState(linked: Boolean, running: Boolean, state: CoreState, usable: Boolean): TileState`**, the spec's
  rules in order: not linked → `TileState(com.xenostar.zapfast.core.data.R.string.connection_not_linked, active =
  false)`; not running → `TileState(…R.string.tile_off, false)`; otherwise `connectionStatus(state, usable)`'s text,
  `active` only for `Connected`. The module uses `nonTransitiveRClass`, so every string is named with `:core:data`'s
  `R`; `tile_label` and `tile_off` are new there, the rest are change 006's.
- **`ConnectionTileService : TileService`** (`@AndroidEntryPoint`), with `LinkedStore`, `ConnectionRunning`,
  `CoreBridge`, `NetworkMonitor` and `ConnectionNotifications` injected:
  - `onStartListening`: on a `MainScope()` made there, collects `combine(linked.linked, running.running,
    bridge.state, monitor.network.map { it.usable })` into `tileState` and updates `qsTile` (label `tile_label`
    "ZapFast", subtitle the state's text, the icon `R.drawable.ic_stat_bolt` from `:service`, state `STATE_ACTIVE` or
    `STATE_INACTIVE`, never `STATE_UNAVAILABLE`); `onStopListening` cancels the scope. Reading these starts neither
    the service nor the core: `bridge.state` is a `StateFlow` the bridge holds whether or not the core runs.
  - `onClick`: opens ZapFast with `ConnectionNotifications`' existing launch intent (`getLaunchIntentForPackage`,
    `FLAG_IMMUTABLE`; its private `open` becomes `internal fun openApp(requestCode)`) and closes the panel:
    `startActivityAndCollapse(PendingIntent)` on Android 14 and later, `startActivityAndCollapse(Intent)` before;
    when locked, `unlockAndRun` first. Opening ZapFast starts the connection as every open does; the tile itself
    sends nothing.
  - **Long press:** Android sends `android.service.quicksettings.action.QS_TILE_PREFERENCES` to an activity that
    declares it; part 2 adds it to `MainActivity` with `destination=linked_device`, behind app lock.
  - Its `toString`s and logs name the state only (AC-25).
- **`TileRequest`:** `suspend fun request(context): TileRequestResult` on Android 13 and later:
  `StatusBarManager.requestAddTileService` with the component, label and icon, on the main executor. The result:
  `TILE_ADD_REQUEST_RESULT_TILE_ADDED` → `Added`; `…_TILE_ALREADY_ADDED` → `AlreadyAdded`; `…_TILE_NOT_ADDED` →
  `NotAdded`; `TILE_ADD_REQUEST_ERROR_REQUEST_IN_PROGRESS` → `InProgress` (the row does nothing); every other
  `TILE_ADD_REQUEST_ERROR_*` (app not in the foreground, bad component, mismatched package, not the current user, no
  status bar service) → `Steps`, the steps sheet. Android 12 gives `Steps`. Called only from that row.
- Test: `TileStateTest` (every row in order; active only for Connected); `ConnectionTileServiceTest` (Robolectric:
  the tile follows each change while listening, stops after; a tap's intent; binding with the service stopped leaves
  `ConnectionService` unstarted and the bridge stopped); `ConnectionRunningTest` (set at foreground, cleared at
  destroy); `TileRequestTest` (each result and each error code; Android 12 gives `Steps`).

### Slice C and item 26

Slice C's parts of part 1 (per-sender frames, `GroupVideoState`, the video question, the `VoiceAndVideo` level) are
written here and built after item 26's bridge pull request. Where item 26's plan names its remote-frame event or its
camera command differently, the build session uses item 26's names and records them in `build.md` (plan question
4). Until part 2's build, `GroupVideoReady` answers `false` ("Pictures, stalls and Voice only").

### Words

Every string is in `:core:data`'s `strings.xml`, beside item 25's call strings. The screens' strings live there too,
not in `:feature:calls`, because `GroupCallState`, `PeopleAnnouncements` and the notifications, all in `:core:data`
or below it, build the same lines the screens show; part 2 reads them from there.

| Key | English |
|---|---|
| `group_call_switch` | Group calls (experimental) |
| `group_call_switch_text` | Ring, answer and join group calls here. Video may freeze. |
| `group_call_experimental` | Experimental |
| `call_group_caller` | %s is calling |
| `call_group_no_caller` | Group call |
| `group_call_voice` | Group voice call |
| `group_call_video` | Group video call |
| `call_group_voice_experimental` | Group voice call · Experimental |
| `call_group_video_experimental` | Group video call · Experimental |
| `call_several_title` (plural) | %1$s and %2$d other / %1$s and %2$d others |
| `group_call_calling` | Calling… |
| `group_call_ringing_people` (plural) | Ringing %d person… / Ringing %d people… |
| `group_call_joining` | Joining… |
| `group_call_connecting` | Connecting… |
| `group_call_in_call` (plural) | %d in call |
| `group_call_in_call_time` | %1$s · %2$s |
| `group_call_ongoing` | %1$s · %2$s (the title, then the count line) |
| `group_call_you` | You |
| `group_call_ringing_person` | Ringing |
| `group_call_you_left` | You left |
| `group_call_ask_title` | Call %s? |
| `group_call_ask_video_title` | Video call %s? |
| `group_call_ask_text` (plural) | This rings its %d member. / This rings its %d members. |
| `group_call_ask_everyone` | This rings everyone in the group. |
| `group_call_ask_camera` | Your camera starts off. |
| `group_call_too_big` | Group calls can ring up to %d people. Start this one on your phone, where you can pick who to ring. |
| `group_call_not_enabled` | WhatsApp hasn't turned on group calls from linked devices for your account yet. Ask someone in the group to call, and answer here. |
| `group_calls_off` | Group calls are off in ZapFast |
| `group_call_link_title` | Call link |
| `call_link_join_voice` | Join voice call? |
| `call_link_join_video` | Join video call? |
| `call_link_strangers` | People you don't know may be on this call. (Video adds `group_call_ask_camera`.) |
| `call_link_failed` | Couldn't join this call. The link may have expired. |
| `call_link_video_on_phone` | Open this video call link on your phone |
| `group_video_paused` | Picture paused |
| `group_video_choppy` | Video is choppy |
| `group_video_voice_only` | Voice only |
| `group_video_show` | Show video |
| `group_call_joined` | %s joined |
| `group_call_left` | %s left |
| `group_call_people_joined` (plural) | %d person joined / %d people joined |
| `group_call_people_left` (plural) | %d person left / %d people left |
| `group_call_changes` | %1$s, %2$s (a join line, then a leave line) |
| `group_call_row_description` | %1$s: %2$s. Ringing: %3$s. Double-tap to see everyone. |
| `call_missed_group_voice` | Missed group voice call from %s |
| `call_missed_group_video` | Missed group video call from %s |
| `call_missed_group_voice_no_caller` | Missed group voice call |
| `call_missed_group_video_no_caller` | Missed group video call |
| `call_missed_group_count` (plural) | %d missed group call / %d missed group calls |
| `tile_label` | ZapFast |
| `tile_off` | Off |

The spec's own words win where the build finds a difference; the build session fixes this table in `build.md`.

### Logging

The classes that act log one line per action through `ZapLog`: `GroupCallsLevelSender`, `GroupCallStarter`,
`DefaultCallRepository`'s group paths, `GroupNoAnswer`, `CallLinks`, `GroupVideoState` and
`ConnectionTileService`. Each line has the kind, the phase or outcome and the roster's counts only ("group calls:
level Voice", "group call: placed", "group call: ringing joined=2 rung=4", "group call: 427", "group call: no
answer", "call link: joined", "group video: voice only", "tile: Connected"); no generation, chat id, name, number,
token or picture (F-SEC-8, AC-25). The pure functions (`groupCallState`, `gridShape`, `tileState`) log nothing.

### Order of work

For the owner's Claude Code session, at the time "When" gives.

1. **`feature/qs-tile-data`** (slice E, runs on today's core, can go first): `ConnectionRunning`, `TileState`,
   `ConnectionTileService`, `TileRequest`, `openApp`, the strings, their tests. Not registered. It also updates
   `docs/system-review/08-notifications-and-system.md`, `build.md`, the handover and the TR-075 triage row.
2. **The fork pull request** (the three-level switch), from the owner's computer, after item 25's two and item 26's
   one.
3. **`feature/group-calls-bridge`:** the submodule move, "Bridge contract" with its tests, `model/`, `CoreBridge`,
   `GroupCallsAtStart` (bound `{ Off }` in `BridgeModule`), `CoreLauncher`, the fakes and their tests. Checks: the
   core build and the Rust checks; then `:core:model`, `:core:bridge` and `:core:testing`; then everything.
4. **`feature/group-calls-data`:** `data/calls/group/` with its tests; the edits to item 25's classes;
   `GroupCallsAtStart` moved to `CallsModule`'s `GroupCallsLevelSender` binding, with `GroupCallsWired` and
   `GroupVideoReady` bound `{ false }`; the notifications and the strings; `TelecomCalls`, `CallService` and
   `ServiceCallIntents`; `docs/system-review/06-calls.md`; the "Document edits". Still nothing registered, started or
   posted, and the core keeps group calls `Off`.
5. **Slice C's bridge and data parts,** after item 26's bridge pull request: per-sender frames and the
   `GroupVideoState` tests against them. `GroupVideoReady` stays `false` (the rule in "Pictures, stalls and Voice
   only").
6. **Part 2:** written at the time "When" gives, agreed, then built.

### Risks

- **The fork change touches every place group calls are read:** its tests run each reader at each level, and a call
  ringing or up across a change; the desktop's tests run unchanged. Riskiest step: 2, because it is the only step
  that changes the core every other item builds on, and it is built from the owner's computer, not this repo's CI.
- **The 427 is matched by the core's own constant:** a new kind of group refusal the core reports with other words
  shows item 25's generic message, never the core's text. `the_427_flag_clears_on_the_next_call_update` pins the
  order (error, then the `Failed` update) and the clearing.
- **Things only WhatsApp's call server decides** (spec "Risks and limits"), checked in part 2's hands-on run in the one
  group the owner names (AC-24), and recorded in `build.md`: whether the primary phone keeps ringing after a decline
  here; whether Leave on a call still ringing others stops their ringing; whether people who declined stay on the
  roster as rung; whether Call back on a call still running rejoins it or starts another (Call back stays either way,
  spec question 4). If the first two differ from the spec, the build stops and the owner is asked. The owner being
  removed from the group mid-call cannot be tried within AC-24's rules; it stays an assumption, covered only by
  `CallRepositoryTest.removedFromGroup` on the fake core.
- **A video call with the camera off from its first frame** depends on item 26's fork change (spec 042); group video
  stays off until the rule in "Pictures, stalls and Voice only" is met.
- **Heat and battery with many pictures:** measured in AC-24's run with a 10-minute group video call; if the phone
  reaches "severe" thermal status or loses more than 5 % battery, the build session brings a fix to the owner before
  group video ships (plan question 3). A fix that changes the fork comes back to the owner too.
- **The tile in a cold process:** binding may start ZapFast's process; `ZapFastApplication.onCreate` must keep
  starting nothing ("The Quick Settings tile"). `ConnectionTileServiceTest` checks the service and the core stay
  stopped; part 2's hands-on run checks it on both phones after a force stop.
- **Community announcements groups (accepted, plan question 8):** the core cannot tell them from other groups, so
  their admins see Voice and Video. Starting one rings the announcements group as WhatsApp allows; no fork change.
- **The three levels (plan question 7):** until part 2 binds `GroupVideoReady` to true, the level sent is at most
  `Voice`, so a group video offer rings only on the owner's phone and the core is never kept busy by a ring ZapFast
  would ignore.

### Proof

These are the criteria part 1 can show. AC-16, AC-19, AC-20, AC-21, AC-24 and AC-26, and the UI and hands-on parts of
the rest, come with part 2. "(data)" marks a criterion whose data and rules part 1 shows; its screens, screenshots
and hands-on runs are part 2's. Tests that wait use `TestScope`'s virtual time and a fixed `Clock`.

| Criterion | Shown by |
|---|---|
| AC-1 (data) | `GroupCallSettingsTest`; `GroupCallRulesTest.switchOff`; `CallLinksTest.switchOff`; `CallLogRepositoryTest.groupRowsWithTheSwitchOff`; `GroupCallsLevelSenderTest`; the fork's `a_call_ringing_or_up_is_kept_when_the_switch_changes` |
| AC-2 | `core_config_sets_group_calls_before_start`; `set_group_calls_reaches_the_core_at_once`; `set_group_calls_with_no_core_waits_for_spawn`; `GroupCallsLevelSenderTest` (each change) |
| AC-3 (data) | `GroupCallStateTest` (titles, caller lines, several-person, ringing avatars, states); `CallNotificationsTest.groupRinging` |
| AC-4 (data) | `GroupCallStateTest.locked`; `CallRepositoryTest.lockedGroup`; `MissedCallsTest.lockedGroup`; `CallLogRepositoryTest.lockedGroupLeftOut` |
| AC-5 (data) | `CallRepositoryTest.noCameraCommandFromStartAnswerOrJoin` |
| AC-6 | `CallRepositoryTest.groupDecline`, `groupAnsweredElsewhere`; `MissedCallsTest.groupMissed` |
| AC-7 (data) | `GroupCallStateTest` (each phase, people row order, rung dimmed flag, counts) |
| AC-8 (data) | `GroupCallStateTest.inThisCall`; `CallNotificationsTest.groupOngoing` |
| AC-9 | `CallRepositoryTest.youLeft`, `groupCallEnded`, `groupConnectionLost`; `GroupNoAnswerTest`; `CallRepositoryTest.groupNoAnswer`, `groupNotTaken` |
| AC-10 (data) | `GroupCallRulesTest` |
| AC-11 (data) | `GroupCallStarterTest` |
| AC-12 | `CallRepositoryTest.group427`, `groupOtherRefusal`, `groupCallUp`; `the_427_error_marks_the_next_failed_group_update_only`, `the_427_flag_clears_on_the_next_call_update` |
| AC-13 (data) | `CallLogRepositoryTest` (group, several-person, link rows); `MissedCallsTest` (group texts, one per group, badge); `GroupCallStarterTest.callBack` |
| AC-14 (data) | `GroupVideoTest` (the grid table, 16 pictures, camera-off avatars); `remote_frames_are_kept_per_sender`, `a_seventeenth_sender_is_not_kept` |
| AC-15 | `GroupVideoTest` (stalls, the chip, Voice only, Show video) |
| AC-17 (data) | `CallLinksTest`; `LinkRouterTest` (call links); `CallRepositoryTest.joinLink`, `leaveWhileJoining`, `linkFailed`; `GroupCallStateTest` (the link's waiting room) |
| AC-18 (data) | `TileStateTest`; `ConnectionTileServiceTest`; `ConnectionRunningTest`; `TileRequestTest` |
| AC-22 | `core_config_sets_group_calls_before_start`, `set_group_calls_reaches_the_core_at_once`, `roster_maps_caller_people_link_and_several`, `join_call_link_maps_and_cancels_by_generation`, `call_log_maps_link_several_and_people`, `the_427_error_marks_the_next_failed_group_update_only`, `call_links_off_error_is_dropped`, `other_call_errors_pass_as_errors`, `remote_frames_are_kept_per_sender`, `a_sender_who_leaves_is_dropped` |
| AC-23 | `group_calls_start_off_in_core_and_on_in_desktop`, `each_level_turns_each_reader`, `a_call_ringing_or_up_is_kept_when_the_switch_changes`, `the_test_override_still_wins`, and the fork's existing tests unchanged |
| AC-25 | `CallsLoggingTest` gains the roster and `CallLink` `toString`s; `debug_hides_rosters_and_tokens`; `scrubber_masks_call_link_tokens` |
| AC-27 (data) | `PhoneOnlyCallsTest.groupVideoOffer`; `each_level_turns_each_reader` (a group video offer at `Voice`); `GroupCallRulesTest.videoOnlyWhenReady`; `CallLinksTest.videoNotReady`; `CallLogRepositoryTest.videoRowBeforeSliceC` |
| AC-28 (data) | `GroupCallStateTest` (privacy id, 40 on a link); `CallRepositoryTest.removedFromGroup`, `coreNotRunning` |

Commands: the core build and the Rust checks; then, module by module, compile, detekt and unit tests for
`:core:model`, `:core:bridge`, `:core:testing`, `:core:data`, `:core:notifications` and `:service`; the bridge's
`androidTest`s that build a `CoreConfig` (with `group_calls`) compile; then
`spotlessCheck detekt lint test verifyRoborazziDebug`.

Hands-on: none in part 1; part 2 holds AC-24's runs.

### Part 2

Written at the time "When" gives. It will hold:
- **the screens:** the group call screen (voice and video, the grid, the people row, the chip), the "In this call"
  sheet, the ringing screen's group lines, the question dialog, the call link sheet and its snackbars, the Voice and
  Video buttons in the group's top bar (step 3a) and Group info (item 22), and the two rows on item 28's screens
  (the switch, "Add to Quick Settings" with the Android 12 steps sheet); DESIGN §11 lines only if the owner asks
  (spec question 11);
- **registering:** the tile service in `:service`'s manifest (`BIND_QUICK_SETTINGS_TILE`, the action
  `android.service.quicksettings.action.QS_TILE`, the `ic_stat_bolt` icon, `TOGGLEABLE_TILE` false), with
  `tools:node="remove"` for it in `:service`'s `androidTest` manifest so the existing service tests bind nothing;
  `QS_TILE_PREFERENCES` on `MainActivity`; the `call.whatsapp.com` intent filter (`autoVerify` off, so Android shows
  the chooser); and the `destination` extras;
- **group calls on:** `GroupCallsWired` bound to `true` with the screens, so `GroupCallsLevelSender` sends `Voice`;
- **group video on:** `GroupVideoReady` bound to `true`, after AC-5's run passes on both phones (the rule in
  "Pictures, stalls and Voice only"), so the level becomes `VoiceAndVideo`;
- **the screenshots** and the hands-on runs (AC-24's rules), with the checks under "Risks" and the heat and battery
  measurement.

### Document edits

In `feature/group-calls-data` (plan question 5):
- **TRD §7.10:** group calls have three levels (off, voice only, voice and video), set at run time by
  `CoreConfig.group_calls` at start and `SetGroupCalls` after; the 427 is read from the core's constant by the
  bridge; remote video frames are kept per sender.
- **TRD §3:** `:service` holds the Quick Settings tile (`service/tile/`).

The PRD and DESIGN are not edited (spec question 11).

### Rejected alternatives

- **A typed 427 event in the fork:** the owner chose a fork change that is only the group calls switch, with three
  levels (spec question 8, plan question 7); the bridge matches the core's own constant, which moves with it.
- **An on/off switch with ZapFast ignoring group video rings before slice C:** the core would stay busy with a ring
  nobody answers for up to 2 minutes, so a normal call in that time would ring only on the phone (plan question 7).
- **Sending the switch only as a command after start:** an offer could arrive before the worker reads it; the start
  value in `CoreConfig` is set before the core connects.
- **Ending a started call that nobody joins inside the core:** a fork change; the app's timer and the core's existing
  `NoAnswer` on hang-up give the same result.
- **Telling the core which pictures to decode:** spec question 12; measured first.
- **The tile reading the connection from the notification:** the notification may be hidden or not yet posted; the
  same flows `ConnectionController` reads give the same words.
- **A toggle tile:** spec "No switch"; `TOGGLEABLE_TILE` stays off so Android shows no switch.

## Questions for the owner

1. **People rung who never join.** WhatsApp's roster may keep them as "Ringing" after their phones stop. Recommendation:
   after 2 minutes of being rung, leave them out of the people row and the "In this call" sheet; the roster itself is
   unchanged.
   **Answer (owner, 2026-12-24):** yes, as recommended.
2. **A group whose member list hasn't loaded** when you tap Voice or Video. Recommendation: wait up to 10 seconds for
   it, and if it still hasn't come, show "Call Family?" with "This rings everyone in the group." in place of the
   count.
   **Answer (owner, 2026-12-24):** yes, as recommended.
3. **Heat and battery in the hands-on run.** Recommendation: a 10-minute group video call in your named group with as
   many cameras on as its members agree to, noting the phone's heat level and the battery drop. If the phone reaches
   the "severe" heat level, or the battery drops more than 5 % in those 10 minutes, the build session brings a fix
   back to you before group video ships.
   **Answer (owner, 2026-12-24):** yes, as recommended.
4. **Group video's bridge parts and item 26.** Item 26's plan isn't written yet. Recommendation: keep slice C's bridge
   and data parts in this plan, built after item 26's bridge, using item 26's names where they differ.
   **Answer (owner, 2026-12-24):** yes, as recommended.
5. **The TRD lines** (group calls switched at run time, the tile in the service module). Recommendation: the build
   session makes them in the data pull request, as listed under "Document edits".
   **Answer (owner, 2026-12-24):** yes, as recommended.
6. **EGM review of this plan** (fresh reviewers; the review tool is added to this session only): run it before you
   agree the plan? Recommendation: yes.
   **Answer (owner, 2026-12-24):** yes, as recommended.
7. **Group video calls before group video is built.** With group calls on, a group video call would still ring in
   ZapFast. Recommendation: the group calls switch gets three levels (off, voice only, voice and video) in the same
   fork change, so group video calls ring only on your phone until part 2 turns group video on. The other way, ZapFast
   ignoring those rings, keeps the core busy for up to 2 minutes, so a normal call in that time rings only on your
   phone.
   **Answer (owner, 2026-12-24):** yes, as recommended.
8. **A community's announcements group.** The core can't tell it from other groups, and its admins can post there, so
   they would see Voice and Video. Recommendation: accept that and note it under "Risks", with no other fork change.
   **Answer (owner, 2026-12-24):** yes, as recommended.

## Decided while building

None.
