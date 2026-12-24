# Plan: groups

**Status:** Draft
**Triage:** [TR-065](../../triage.md) · **Spec:** [spec.md](spec.md) · **Branch:** `feature/groups-data` from `main`;
part 2 on `feature/groups-screens` (see "Two parts")
**EGM review:** not run

<!-- Status becomes: Agreed (engineer, YYYY-MM-DD) | Building | Built | Merged (PR n) | Dropped: reason.
     EGM review becomes the result line written by the egm-gate skill, or: skipped (role, YYYY-MM-DD): reason.
     It must be one of those two before the status is Agreed.
     No file changes before Agreed. Ready when someone else could build from this alone, without making a choice. -->

## Detailed Implementation Plan

### Two parts

Like items 13 to 21 ([PR 58](https://github.com/Mrunal-Shah7/whatsapp-expressive/pull/58) to
[PR 89](https://github.com/Mrunal-Shah7/whatsapp-expressive/pull/89)), this plan holds only what the UI overhaul does
not touch. The screens wait for step 3a (the conversation's top bar and composer, where the header tap and the mention
popup go) and step 3b (the chat list's FAB menu and the shared transitions).

- **Part 1, this plan:** the fork pull request, the bridge's new commands and events, the model types, the bridge
  flows, and the repositories and plain functions behind every slice: group details and leaving (A), editing and the
  group photo (B), running a group, the invite link, the invite messages and join requests (C), New group (D), and
  mentions (E). Nothing on screen changes, and nothing the owner can reach sends a new command.
- **Part 2, outline below, detailed after steps 3a and 3b merge:** the screens, view models, strings, navigation and
  hands-on runs. It goes back to the owner for agreement before it is built.
- **When building starts:** after the UI overhaul is done and the items below have merged, in the owner's own Claude
  Code session; nothing is built in this environment (owner, 2026-12-22).

### What part 1 needs from items 10, 13, 15, 17 and 21

They are built and merged before this item, so this plan adds none of their pieces. If one of them is not merged
when building starts, the builder stops and asks the owner.

- **Item 10** ([change 018](../018-composer/spec.md), merged): `ComposerRepository.send` and `edit`
  (`core/data/ComposerRepository.kt` 38-40, 137-143), which gain a `mentions` parameter here.
- **Item 13** ([plan 028](../028-media-send/plan.md), agreed): `PhotoEdit(quarterTurns, crop: CropRect?)` and the
  photo preparation steps 4 and 5 ("Photo preparation"), which the group photo reuses; the crop editor itself is part
  2's.
- **Item 15** ([plan 030](../030-share-and-links/plan.md), agreed): `FfiCommand::EnsureChat` and `CoreBridge.known`
  (`KnownChat`), for the invite messages.
- **Item 17** ([plan 032](../032-chat-list-actions/plan.md), agreed): `FfiCommand::DeleteChat`,
  `ChatActionRepository.delete` and `outcomes` (Exit and delete, Delete group) and `mute` (Notifications);
  `ChatRepository.chat(id)`.
- **Item 21** ([plan 036](../036-contacts-and-new-chat/plan.md), agreed): `ContactOrder`, `ChatSearch.matchesWords`,
  `ContactRepository.saved`, `Numbers` and `NumberCheck` (New group's typed number), `ChatStarter` (Message
  {first name}, the invite messages), `AvatarRepository` (member and group photos; a group's photo is asked for by
  the group's id as any other), `SharedRepository` (group info's media row) and `Names.member`.

### Fork requirements

One fork pull request on `Mrunal-Shah7/zapfast`, branch `android-core`, made by the owner from their computer
(CLAUDE.md: changes to the core go in the fork's clone, `~/src/zapfast-fork`, by pull request inside the fork;
"Bundle core changes": this is the item's only fork change). It is cut after item 21's fork pull request merges (spec
"Concerns", "Fork order"). This repository then moves its submodule pointer once, in step 4's pull request. Paths are
in `core/zapfast/src/` at `f3e6f0b`; `worker.rs` is `backend/worker.rs`, `worker/group_admin.rs` is
`backend/worker/group_admin.rs` and `worker/new_group.rs` is `backend/worker/new_group.rs`. The library is
whatsapp-rust at `719f294`. Line numbers move with items 13 to 21's fork changes; the builder finds each place by the
function named.

The fork's checks are the ones its CI runs on a pull request to `android-core`: `.github/workflows/ci.yml` and
`.github/workflows/android-core.yml`, plus CLAUDE.md's `cargo test --locked --no-default-features --features core`
in `core/zapfast`.

1. **Created time and creator** (intent question 2).
   - `model.rs`, `GroupSettings` (330, `#[serde(default)]`): two fields, `created_at: Option<i64>` (seconds) and
     `creator: Option<String>` (canonical chat id). They ride in the `group_settings` JSON column the archive already
     keeps, so no column or migration is added.
   - `worker/group_admin.rs`, `settings_of` (431): `created_at` from `metadata.creation_time` (`i64::try_from`, `None`
     when it does not fit), `creator` from `metadata.creator_pn` or else `metadata.creator`, through
     `canonical_jid(…, lids)` as members are.
   - `worker/new_group.rs`, `create_group` (43): the `settings` it builds get `created_at` from `CreatedGroup`'s
     `created_at` and `creator` from the owner's own canonical id when the metadata names none.
   - Tests in `worker/group_admin.rs`: `settings_keep_the_creation_time_and_creator` (a metadata with both, a privacy
     id creator with a phone number, neither); in `model.rs`: `old_settings_json_reads_without_creation` (`{}` and the
     JSON `f3e6f0b` writes both read with `None`).
2. **The "share link" permission** (intent question 3).
   - `group_admin.rs`, `Permission` (the enum with `ALL`): a fifth variant `ShareLink`; `ALL` gains it after
     `AddMembers`; `kind()` "share link"; `value(chat)` reads `chat.group_settings.members_share_link`; `label` and
     `description` as the desktop's other rows, English "Invite via link" and "Let members see and share the group's
     invite link".
   - `worker/group_admin.rs`, `set_group_permission` (128): `ShareLink` calls
     `client.groups().set_member_link_mode(&jid, if members { MemberLinkMode::AllMemberLink } else {
     MemberLinkMode::AdminLink })`; on success the stored settings' `members_share_link` is set and the chat emitted,
     as `AddMembers` does today; its failure goes through `failure_of` like the rest.
   - Tests: `share_link_sets_the_member_link_mode` (the library call made with each mode; the settings saved on
     success, unchanged on each failure), and `Permission::ALL` still round-trips through `kind()`.
3. **Join requests** (intent question 4).
   - `backend.rs` commands, beside `SetGroupPermission` (754): `ListJoinRequests { chat: ChatId }`;
     `AnswerJoinRequests { chat: ChatId, people: Vec<ChatId>, approve: bool }`; internal `JoinRequestsRead { chat,
     result: Result<Vec<JoinRequest>, Failure> }` and `JoinRequestsDone { chat, approve, result:
     Result<Vec<MemberAnswer>, Failure> }`.
   - `backend.rs` events, beside `GroupMemberChanged` (1619): `JoinRequests { chat, result: Result<Vec<JoinRequest>,
     Failure> }`, `JoinRequestsAnswered { chat, approve: bool, result: Result<Vec<MemberAnswer>, Failure> }` and
     `JoinRequestsChanged { chat }`; `pub struct JoinRequest { pub id: ChatId, pub asked_at: Option<i64> }` beside
     `MemberAnswer` (1746).
   - `worker/group_admin.rs`: `list_join_requests` calls `client.groups().get_membership_requests(&jid)` and maps each
     `MembershipRequest { jid, request_time }` to a canonical id and seconds; `answer_join_requests` calls
     `approve_membership_requests` or `reject_membership_requests` with the people's jids and maps each
     `ParticipantChangeResponse` to `MemberAnswer { id, error }` (its `error` code as text, `None` when `is_ok`). With
     no client or jid, each emits its event with `Err(Failure::Offline)` at once. Errors go through `failure_of`.
     After an approve with at least one accepted, `request_group_info(&chat, true)`, so the new members land.
   - `worker.rs`, the `GroupUpdate` arm (4598-4710): for `CreatedMembershipRequests`, `RevokedMembershipRequests` and
     `MembershipApprovalRequest`, emit `JoinRequestsChanged { chat }` before the arm's closing
     `request_group_info`.
   - The private-content gate in `emit()`: `JoinRequests` carries people's ids, so it joins the list held back while
     `!privacy_ready`, as item 21's `About` does; the app's wait then ends with no answer ("Join requests" below).
   - Tests: `join_requests_are_listed_newest_first` (the worker keeps WhatsApp's order; the app sorts),
     `join_requests_without_a_client_report_offline`, `answering_maps_each_person` (one accepted, one with an error),
     `an_approval_refreshes_the_group`, `request_notifications_say_requests_changed` (each of the three actions emits
     `JoinRequestsChanged`; another action does not), `join_requests_wait_for_privacy`.
   - **Approval turned off:** WhatsApp's adding of everyone waiting when approval is turned off is server behaviour a
     unit test cannot show. The dialog stays; it is checked only in a hands-on run with a second number the owner
     names, and build.md lists it as not checked otherwise (owner, 2026-12-24, question 2).
4. **Typed answers for edits and leaving** (spec question 1).
   - `backend.rs` `GroupEdited` (773): its `result` becomes `Result<(), crate::group_admin::Failure>`. The three
     spawns in `set_group_name`, `set_group_description` and `set_group_picture` (worker.rs 9586-9725) map the
     library's error through `failure_of` instead of `to_string()`; `group_edit_refused` is replaced by
     `matches!(failure, Failure::Refused)`.
   - `backend.rs` events, beside `GroupSaving` (1697): `GroupChanged { chat: ChatId, change: GroupChange, result:
     Result<(), Failure> }` with `pub enum GroupChange { Name, Description, Picture, PictureRemoved }`, and
     `GroupLeft { chat: ChatId, result: Result<(), Failure> }`.
   - `group_edited` (9727): for `Name`, `Description` and `Picture`, emit `GroupChanged` with the result after what it
     does today. `Timer` emits nothing new (item 23's).
   - The early returns that send nothing today answer too, so the app never waits on silence:
     `set_group_name` and `set_group_description` with nothing to change emit `GroupChanged { result: Ok(()) }`;
     `may_edit_group` false emits `Err(Refused)`; no client or jid emits `Err(Offline)`; a name or description over
     the limit emits `Err(Failed)`. `set_group_picture` the same for its refused and offline returns.
   - `group_created` (new_group.rs 143): a staged photo it cannot read emits `GroupChanged { change: Picture, result:
     Err(Failed) }`, so a new group's photo always answers.
   - `leave_group` (9809): for a group (not a channel), `GroupLeft { result: Ok(()) }` after `finish_leave`, and
     `Err(Offline)` or `Err(failure_of(&error))` on its two failure paths, after today's events.
   - **The desktop keeps its words:** every `Event::Error` these functions emit today stays, so ZapFast desktop's
     toasts are unchanged; the bridge drops those texts ("Bridge contract"). `src/app.rs`'s event match gets an arm
     that ignores `GroupChanged`, `GroupLeft`, `JoinRequests`, `JoinRequestsAnswered` and `JoinRequestsChanged` if it
     has no catch-all; any other exhaustive match the compiler names gets the same.
   - Tests: `edits_answer_with_their_result` (each change, accepted and each failure),
     `an_edit_with_nothing_to_change_answers`,
     `an_edit_not_allowed_answers_refused`, `an_edit_offline_answers_offline`, `leaving_answers` (accepted, offline,
     refused), and today's error-text tests still pass.
5. **Settings in the create request** (spec question 6).
   - `backend.rs` `CreateGroup` (728) gains `expiration: u32` (seconds, 0 for off), `members_add: bool`,
     `members_share_link: bool` and `approval: bool`; `worker.rs`'s `CreateGroup` arm (8263) passes them on.
   - `create_group`: `GroupCreateOptions::new(subject)` adds `.with_ephemeral_expiration(expiration)`,
     `.with_member_add_mode(if members_add { AllMemberAdd } else { AdminAdd })`, `.with_member_link_mode(if
     members_share_link { AllMemberLink } else { AdminLink })` and `.with_membership_approval_mode(if approval { On }
     else { Off })`, the library's own setters (`wacore/src/iq/groups.rs` 261).
   - `CreatedGroup` (1756) gains `expiration: u32`, from the confirmed metadata's `ephemeral` (its expiration, 0 when
     none), else the requested one; `group_created` (new_group.rs 143) files it with `archive.set_ephemeral(chat,
     expiration, created_at)` before it emits the chat.
   - The desktop's `CreateGroup` (`src/app.rs` 10172, its test at 19852, `src/demo.rs` 10865 and 10998) passes 0,
     `true`, `false`, `false`: the library's defaults, so the desktop's groups come out as today.
   - Tests in `worker/new_group.rs`: `create_sends_the_settings` (each of the four reaches the options; checked
     through the options the worker builds, by moving their construction into `fn create_options(…) ->
     GroupCreateOptions` with its own test), `a_new_group_files_its_timer`.

Nothing else in the fork changes.

### Bridge contract (`rust/zapfast-ffi/src/`)

Every new record is `#[derive(uniffi::Record, Clone, PartialEq, Eq)]` with a hand-written `Debug`; every new enum is
`#[derive(uniffi::Enum, Clone, Copy, Debug, PartialEq, Eq)]`. Each new `FfiCommand` arm in the command `Debug` prints
the variant name only; each new `FfiEvent` arm prints the variant name and the outcome (failure kind, counts), never
a chat id, member id, name, description, link or code (spec "Logs", AC-22).

- **`api.rs`, `FfiChat` gains** `group: Option<FfiGroup>`, after the fields items 14, 17 and 21 add; `None` for every
  chat that is not a group. Its `Debug` adds `.field("group", &self.group.is_some())`.
- **`FfiGroup`:** `description: String`, `may_edit_info: bool`, `may_add: bool`, `may_share_link: bool`,
  `may_manage: bool`, `may_mention_everyone: bool` (the core's `can_edit_info`, `can_add_members`,
  `can_share_invite_link`, `can_manage_group`, `can_mention_everyone`, `model.rs` 463-516, so the app never
  recomputes a rule), `info_locked: bool`, `announce: bool`, `members_add: bool`, `members_share_link: bool`,
  `approval: bool` (the switches as they stand, for Group permissions), `admins: Vec<String>`, `creator:
  Option<String>` (fork requirement 1; before it, the first of `super_admins`), `created_at_s: Option<i64>`. `Debug`
  prints the flags and `admins.len()` only.
- **Enums:** `FfiGroupFailure { Offline, Timeout, Refused, RateLimited, Failed }` (the core's `group_admin::Failure`);
  `FfiRefusal { Privacy, RecentlyLeft, Full, Other }`; `FfiGroupPermission { EditInfo, SendMessages, AddMembers,
  ShareLink, ApproveMembers }`; `FfiMemberChange { Promote, Demote, Remove }`; `FfiGroupChange { Name, Description,
  Photo, PhotoRemoved }`; `FfiCreateFailure { Offline, Timeout, Refused, RateLimited, NotAccepted, Failed }` (the core's
  `NoName`, `NameTooLong` and `NoMembers`, which the app never sends, map to `NotAccepted`).
- **Records:** `FfiRefused { id: String, reason: FfiRefusal }`; `FfiJoinRequest { id: String, asked_at_s:
  Option<i64> }`; `FfiRequestAnswer { id: String, accepted: bool }`.
- **Commands** (each maps to the core command of the same meaning):
  - `SetGroupName { chat, name }`, `SetGroupDescription { chat, description }`, `SetGroupPhoto { chat, jpeg:
    Option<Vec<u8>> }` (the core's `SetGroupPicture`);
  - `LeaveGroup { chat }` (the core's `LeaveGroup { archive: false }`);
  - `GroupInviteLink { chat, reset: bool }`, `AddGroupMembers { chat, members: Vec<String> }`, `SetGroupPermission {
    chat, permission: FfiGroupPermission, members: bool }`, `ChangeGroupMember { chat, member, change:
    FfiMemberChange }`;
  - `CreateGroup { request: u64, name, members: Vec<String>, photo_path: Option<String>, expiration_s: u32,
    members_add: bool, members_share_link: bool, approval: bool }`;
  - `ListJoinRequests { chat }`, `AnswerJoinRequests { chat, people: Vec<String>, approve: bool }`;
  - `SendText` and `EditText` gain `mentions: Vec<String>` (slice E), replacing `map.rs`'s `mentions: Vec::new()`
    (70, 77). Their existing callers pass an empty list.
- **Events:**
  - `GroupChanged { chat, change: FfiGroupChange, failure: Option<FfiGroupFailure> }` and `GroupLeft { chat, failure:
    Option<FfiGroupFailure> }`;
  - `GroupInviteLink { chat, reset: bool, link: Option<String>, failure: Option<FfiGroupFailure> }`;
  - `GroupMembersAdded { chat, added: Vec<String>, refused: Vec<FfiRefused>, failure: Option<FfiGroupFailure> }`;
  - `GroupPermissionSaved { chat, permission, failure }`, `GroupMemberChanged { chat, member, change, failure }`;
  - `GroupCreated { request: u64, chat: Option<String>, unadded: Vec<String>, failure: Option<FfiCreateFailure> }`;
  - `JoinRequests { chat, requests: Vec<FfiJoinRequest>, failure: Option<FfiGroupFailure> }`,
    `JoinRequestsAnswered { chat, approve: bool, answers: Vec<FfiRequestAnswer>, failure: Option<FfiGroupFailure> }`,
    `JoinRequestsChanged { chat }`.
  - `GroupSaving` stays unmapped (`map.rs` 524): the app keeps its own saving state.
- **`map.rs`, commands:** the commands above; `exposed` (89) adds them, and its doc list names change 037.
- **`map.rs`, events:** each core event above to its bridge event (`Ok` to `failure: None`); the five that are `=> None`
  today (508-512) move out of that arm. The invite link crosses only as `link`, from `InviteLink::as_str`.
- **`chats.rs`:** `chat()` (26) fills `group` for `ChatKind::Group` from the core's `Chat`.
- **`chats.rs`, `GROUP_ERROR_TEXTS`:** the `Event::Error` texts that fork requirement 4 answers with a typed event
  ("Connect to WhatsApp to change the group's name.", "…description.", "…photo.", "Only admins can change this
  group's name and photo.", "Could not rename the group.", "Could not change the group's description.", "Could not
  change the group's photo.", "Could not remove the group's photo.", "Could not leave the group.", and the two
  "A group … can have at most" texts by their start) map to `None`, so no English text reaches the app beside the
  typed answer. Before the pointer moves (step 2), only "Could not leave the group." is in the list (see "Leaving").
- **Tests** (`tests.rs`):
  - `group_chats_carry_their_details` (an admin, a member when only admins edit, the creator known and not, a 1:1 with
    `None`);
  - `group_commands_reach_the_core` (each command to its core command, `SendText` and `EditText` with mentions, and
    `"mention-all"` passed through as the core's `mentions::ALL_ID`);
  - `group_events_map` (each event with success and each failure kind; `NoName` to `NotAccepted`);
  - `group_error_texts_are_dropped` (each text gives no event; another text still gives `Error`);
  - `group_debug_hides_everything` (every new command, event and record printed with sample names, ids, a link and a
    description shows none of them).

### The model types (`:core:model`, `model/Groups.kt`)

Each type's `toString` names its fields' kinds and counts only, never an id, name, description or link; a test per
type checks it (AC-24).

- **`ChatSummary` gains** `group: GroupDetails? = null`, after the fields items 14, 17 and 21 add; its `toString` adds
  `group=${group != null}`. The default keeps every call site and fixture.
- **`GroupDetails`** mirrors `FfiGroup`: `description`, `mayEditInfo`, `mayAdd`, `mayShareLink`, `mayManage`,
  `mayMentionEveryone`, `infoLocked`, `announce`, `membersAdd`, `membersShareLink`, `approval`, `admins:
  Set<String>`, `creator: String?`, `createdAtMs: Long?`.
- **Enums:** `GroupFailure { NotConnected, Timeout, Refused, RateLimited, Failed }` (the bridge's `Offline` is the
  model's `NotConnected`, as item 17's names it); `Refusal`, `GroupPermission`, `MemberChange`, `GroupChange`,
  `CreateFailure` as the bridge's.
- **`InviteLink(value: String)`**, a class with `toString() = "InviteLink"` (no data class, so its value never prints);
  **`JoinRequest(person: String, askedAtMs: Long?)`**; **`Refused(person: String, reason: Refusal)`**.
- **`GroupEvent`**, a sealed interface with one class per bridge event (`Changed`, `Left`, `Link`, `MembersAdded`,
  `PermissionSaved`, `MemberChanged`, `Created`, `Requests`, `RequestsAnswered`, `RequestsChanged`).
- **Outcomes the repositories return:** `GroupOutcome` (`Done`, `Failed(failure)`); `LinkOutcome` (`Got(link)`,
  `Failed(failure)`); `AddOutcome` (`Added(added, refused)`, `Failed(failure)`); `RequestOutcome` (`Done`,
  `AlreadyAnswered`, `Failed(failure)`); `CreateOutcome` (`Made(chat, unadded, notSet: List<GroupSetting>)`,
  `NotMade(failure)`, `NoAnswer`) with `GroupSetting { EditInfo, SendMessages, Photo }`.

### Bridge flows (`CoreBridge`, `RealCoreBridge`)

- `CoreBridge` gains `val groupEvents: SharedFlow<GroupEvent>`. `RealCoreBridge` backs it with
  `MutableSharedFlow(extraBufferCapacity = CONVERSATION_BUFFER, onBufferOverflow = SUSPEND)`, as its conversation
  events; its `when (event)` (RealCoreBridge.kt 209-261, no `else`) gains the new arms, mapped in a new
  `GroupMappers.kt` beside `ConversationMappers.kt`.
- `FfiChat.toModel()` (RealCoreBridge.kt 367) maps `group`.
- `FakeCoreBridge` (`:core:testing`) answers each new command from a script the test sets: success, each failure, no
  answer, a late answer; its sample data gains a group of 1,024 members from DESIGN §12's names (AC-25), an admin
  group, a members-edit group, a left group and two join requests. It records every command sent.
- `RealCoreBridgeTest` gains `groupEventsArrive` (each event mapped) and `groupChatsCarryDetails`.

### The wait and the in-flight rule (every repository below)

- **The wait:** every group command waits 30 seconds for its answer (the spec's "no answer in time"; the same wait
  item 23 uses for its timer), then gives `Failed(Timeout)`; creating a group waits 60 seconds, since the core makes
  two requests (create, then reading the members back). A late answer after the wait is ignored by the waiter but
  still updates the chat, which the core does.
- **Not connected:** before sending, each call reads `ConnectionStatus` (`core/data/ConnectionStatus.kt`); while not
  connected it returns `Failed(NotConnected)` and sends nothing (spec: "nothing sent").
- **One request at a time:** a call made while the same call (same chat, same action and target) waits joins the
  first one's answer instead of sending again (spec "Two taps"). Implemented with a `Mutex`-guarded
  `MutableMap<Key, Deferred<…>>` in each repository.

### Group details and leaving (`data/groups/GroupRepository.kt`, slices A, B and C)

`interface GroupRepository`, `@Singleton class DefaultGroupRepository @Inject constructor(bridge: CoreBridge,
connection: ConnectionStatus, chats: ChatRepository, actions: ChatActionRepository)`, bound in `DataModule`:

- `fun group(chat: ChatId): Flow<ChatSummary?>`, from item 17's `ChatRepository.chat(id)`; the group's details are
  its `group`, live as the core re-reads the group (AC-20's data half).
- `suspend fun rename(chat, name: String): GroupOutcome`, `describe(chat, description: String)`, `setPhoto(chat, jpeg:
  ByteArray?)`, each sending its command and waiting for the matching `GroupEvent.Changed`. The name and description
  are trimmed and checked first against `GroupLimits` (below); over a limit or a blank name returns `Failed(Failed)`
  and sends nothing (the screens stop typing at the limit, so this is a guard).
- `suspend fun leave(chat): GroupOutcome`: sends `LeaveGroup` and waits for `GroupEvent.Left`.
- `suspend fun leaveAndDelete(chat): LeaveDelete` (`Deleted`, `LeftNotDeleted(failure)`, `NotLeft(failure)`): `leave`,
  then item 17's `actions.delete(chat)` only when leaving worked (spec "Leaving").
- `suspend fun inviteLink(chat, reset: Boolean): LinkOutcome`, `add(chat, people: List<String>): AddOutcome`,
  `setPermission(chat, permission, members: Boolean): GroupOutcome`, `changeMember(chat, member, change):
  GroupOutcome`. `add` drops people already in the group before sending.
- **Leaving before the fork:** until step 4 moves the pointer, the core sends no `GroupLeft`. `leave` then treats the
  chat arriving with `left = true` as `Done` and the bridge's one pre-fork text ("Could not leave the group.", mapped
  to `GroupLeft { failure: Failed }` until step 4 replaces it) as the failure. Step 4 removes this path (see "Order
  of work").
- **`GroupLimits`** (`data/groups/GroupLimits.kt`): `NAME = 100`, `DESCRIPTION = 2048`, `fun length(text: String):
  Int = text.codePointCount(0, text.length)` (code points, as the core's `chars().count()`); a test checks emoji,
  right-to-left text and the two limits (AC-7's data half).
- **The invite link is held nowhere:** `inviteLink` returns it to its caller and keeps no copy; nothing in the
  repository, its log or its state holds it after the call returns (spec "The invite link").

### The group photo (`core/media/GroupPhotoMaker.kt`, slices B and D)

`class GroupPhotoMaker @Inject constructor(@ApplicationContext context)`: `suspend fun make(source: String, edit:
PhotoEdit): ByteArray?`, on `Dispatchers.IO`:

1. Decode `source` (a content URI, or the camera's own file path, as item 13's `PhotoPreparer` takes it) through
   `ImageDecoder` with a target size whose shorter side is at most 2,048 px.
2. Apply `edit` as item 13's "Photo preparation" steps 4 and 5 (quarter turns, then the crop). The crop editor is
   locked square in part 2; if the result is not square, the centre square is taken.
3. Scale to at most 640 × 640 px (the core's `PROFILE_PICTURE_SIDE`) with filtering.
4. `Bitmap.compress(JPEG, 85, …)`: a new JPEG from the pixels only, so no location, camera or other EXIF details go
   with it (spec "Editing").

`null` when the photo cannot be read. Edit group sends the bytes with `setPhoto`; New group writes them to a cache file
for the core ("New group"). Test: `GroupPhotoMakerTest` (device, run by `scripts\phone-tests.ps1` with the rest; the
owner is told first): a 4,000 × 3,000 photo with GPS and camera tags gives a 640 × 640 JPEG whose `ExifInterface` has
no GPS, make or model tags; a quarter turn and a crop give the expected corner colours (AC-8's data half).

### Group members (`data/groups/GroupMembers.kt`, slices A and E)

Plain functions, no state:

- `fun ordered(chat: ChatSummary, own: Set<String>, saved: Map<String, Contact>, names: Names): List<Member>` with
  `Member(id, name, number: String?, admin: Boolean, creator: Boolean, own: Boolean, saved: Boolean)`: "You" first,
  then admins, then the rest; within each, saved contacts by item 21's `ContactOrder`, then people not saved by name.
  One row per person: an id the core lists twice (number and privacy id) is one row under the id the core uses.
- `fun search(members: List<Member>, query: String): List<Member>`: item 21's `ChatSearch.matchesWords` on the name and
  digits on the number, as New chat's search.
- `fun mentionable(members: List<Member>, query: String, everyone: Boolean): List<Mentionable>`: the members but the
  owner, matched as the spec's "Who is listed"; `Mentionable.Everyone` first when `everyone` and the query is a prefix
  of "all" or "everyone" or empty.
- Tests: `GroupMembersTest` (order, admins, the creator, saved and not, privacy id only, one row for a person with
  both ids, search by name, accents and digits, the empty query) and `MentionableTest` (prefixes, a space inside "Ada
  L", Everyone at 32 and 33 members as the core decides it, the owner left out). Speed (AC-25's data half): `ordered`,
  `search` and `mentionable` over the 1,024-member sample each finish in under 16 ms, the median of 20 runs after 5
  warm-up runs, in a JVM unit test.

### Mentions (`data/groups/MentionText.kt`, slice E)

The composer shows names; WhatsApp's text carries "@" and the person's user part (spec "Sending"). Plain functions:

- `data class MentionSpan(start: Int, end: Int, id: String)`: a mention in the shown text, `start` at its "@".
- `fun encode(shown: String, spans: List<MentionSpan>): Encoded(text, ids)`: each span's text replaced by "@" and the
  user part of its id (the part before "@" in the id), or "@all" for the everyone id `"mention-all"` (the core's
  `mentions::ALL_ID`, checked by the bridge test); `ids` in order, without repeats. Spans that no longer cover an "@"
  word (typed inside) are dropped by the composer before this call, so `encode` trusts its spans.
- `fun decode(text: String, mentions: List<MessageMention>, name: (String) -> String): Decoded(shown, spans)`: the
  reverse, for editing a sent message (item 11) and from the received mentions the message already carries; an "@…"
  with no matching mention stays plain text.
- `ComposerRepository.send` and `edit` gain `mentions: List<String> = emptyList()`, passed to `SendText` and
  `EditText`.
- Tests: `MentionTextTest` (two mentions and "@all" encoded; decode gives the names back; a removed span is not sent;
  a name with emoji and one right to left; the same person twice), `ComposerRepositoryTest` gains
  `mentionsReachTheCore` (AC-19's data half).

### The invite messages (`data/groups/InviteSender.kt`, slice C)

`class InviteSender @Inject constructor(starter: ChatStarter, composer: ComposerRepository)`: `suspend fun send(text:
String, people: List<String>): Int`:

- For each person, item 21's `ChatStarter` opens their chat (made on this device when missing, through item 15's
  `EnsureChat`); a person it cannot open (a privacy id with no chat) is skipped.
- Then `composer.send(chat, text, quoteId = null, card = null)`: the same send path as any text (spec question 4). It
  returns the number of sends that went out (`send` returned true); a failed send is item 10's failed message in that
  chat.
- The text is built by the caller from the group name and the link; `InviteSender` neither logs nor keeps it.
- `fun invitable(refused: List<Refused>, known: List<KnownChat>): List<String>`: the people refused for privacy who
  can be messaged (spec: a privacy id only when a chat can be made for them).
- Test: `InviteSenderTest` on the fake core (three people, one send fails, one privacy id without a chat; one
  message each; nothing sent before `send`).

### Join requests (`data/groups/JoinRequestRepository.kt`, slice C)

`interface JoinRequestRepository`, `@Singleton class DefaultJoinRequestRepository @Inject constructor(bridge,
connection)`:

- `fun requests(chat: ChatId): Flow<List<JoinRequest>?>`: while collected and connected, sends `ListJoinRequests` once,
  then again on each `GroupEvent.RequestsChanged` for this chat; emits the list newest first (by `askedAtMs`, unknown
  last), or `null` while not connected or before the first answer, which group info reads as "leave the row out".
  A failed read emits `null` and is read again on the next change or the next collection. Nothing is cached between
  collections (spec: no count is kept).
- `suspend fun answer(chat, person, approve: Boolean): RequestOutcome`: sends `AnswerJoinRequests` for one person and
  waits for `RequestsAnswered`. Accepted gives `Done`. A per-person error rereads the list: if the person is gone,
  `AlreadyAnswered`; if still listed, `Failed(Failed)`. A whole-request failure gives `Failed(failure)`.
- Test: `JoinRequestRepositoryTest` on the fake core (0, 1, 3 requests in order; approve, reject; already answered;
  still listed after an error; a change while collected rereads; not connected emits `null` and sends nothing)
  (AC-13's data half).

### New group (`data/groups/NewGroupRepository.kt`, slice D)

`interface NewGroupRepository`, `@Singleton class DefaultNewGroupRepository @Inject constructor(bridge, connection,
groups: GroupRepository, @ApplicationContext context)`:

- `suspend fun create(group: NewGroup): CreateOutcome` with `NewGroup(name, members: List<String>, photo: ByteArray?,
  expirationS: Int, permissions: NewGroupPermissions)` and `NewGroupPermissions(editInfo = true, sendMessages = true,
  addMembers = true, shareLink = false, approval = false)`: the library's defaults for a new group (spec "Group
  permissions" under New group).
  1. The photo, when present, is written to `cacheDir/new-group/<random UUID>.jpg`; its path goes in `photo_path`.
  2. `CreateGroup` with a fresh `request` id (an `AtomicLong` seeded from `System.nanoTime()`), the name, members,
     timer, and `members_add`, `members_share_link`, `approval` from the permissions.
  3. Waits 60 seconds for `GroupEvent.Created` with this `request`.
  4. On a group: for `editInfo = false`, `groups.setPermission(chat, EditInfo, members = false)`, then for
     `sendMessages = false`, `SendMessages` the same, one after the other; each that fails joins `notSet`. When a
     photo was sent, the core sets it right after filing the group (`group_created` calls `set_group_picture`), so
     the repository also waits for that chat's `GroupEvent.Changed` with `Photo` (the same 30 seconds); a failure or
     no answer joins `notSet` as `Photo`. The waits run together. Returns `Made(chat, unadded, notSet)`.
  5. A failure gives `NotMade`; the wait running out gives `NoAnswer`.
  6. The cache file is deleted once the answer arrives or the wait ends.
- `val late: Flow<CreateOutcome.Made>`: a `Created` for a request whose wait ended, with the follow-up settings
  applied as in step 4, for a New group screen still open (spec "No answer in time"); once no one collects it, the
  late group just appears in the list, as the core files it.
- Unadded people: the core's create answer says who was not added but not why; part 2 lists them under the privacy
  reason, with Invite via link (owner, 2026-12-24, question 1).
- Test: `NewGroupRepositoryTest` on the fake core (made; made with a timer, Invite via link on and Send messages off
  with the last failing; made with two not added; each `CreateFailure`; no answer then a late group, collected and
  not; two calls send one request; the cache file gone after each answer) (AC-16's data half).

### Logging

Each repository logs with `android.util.Log`, level info, its own tag (`Groups`, `GroupPhoto`, `JoinRequests`,
`NewGroup`, `Invites`): the action and its outcome's class name and counts only ("add: 3 sent, 1 refused"). No group
name, description, member id, name, number, link, invite code or mention (spec "Logs", AC-24). The tests that check log
lines run on Robolectric and read them with its `ShadowLog`, as item 21's do.

### Files that change

`main/` is `src/main/kotlin/com/xenostar/zapfast/<module path>/`; `test/` is `src/test/kotlin/...` in the same module.

| File | Change |
|---|---|
| `core/zapfast` (submodule) | pointer moved to the fork's merge of "Fork requirements" (step 4) |
| `rust/zapfast-ffi/src/api.rs` | edited: `FfiChat.group`, `FfiGroup`, the records, enums, commands, events and `Debug` arms above |
| `rust/zapfast-ffi/src/map.rs` | edited: the commands, events, `exposed`, `SendText` and `EditText` mentions |
| `rust/zapfast-ffi/src/chats.rs` | edited: `chat()` fills `group`; `GROUP_ERROR_TEXTS` |
| `rust/zapfast-ffi/src/tests.rs` | edited: the five tests above |
| `android/core/model/main/.../core/model/Groups.kt` | new: "The model types" |
| `android/core/model/main/.../core/model/ChatSummary.kt` | edited: `group` |
| `android/core/model/test/.../core/model/GroupsTest.kt` | new: each `toString` |
| `android/core/bridge/main/.../core/bridge/CoreBridge.kt`, `RealCoreBridge.kt` | edited: `groupEvents`, the new arms, `group` in `toModel` |
| `android/core/bridge/main/.../core/bridge/GroupMappers.kt` | new: the event and record mappers |
| `android/core/bridge/test/.../core/bridge/RealCoreBridgeTest.kt` | edited: the two tests above |
| `android/core/data/main/.../core/data/groups/GroupRepository.kt`, `GroupLimits.kt`, `GroupMembers.kt`, `MentionText.kt`, `InviteSender.kt`, `JoinRequestRepository.kt`, `NewGroupRepository.kt`, `InFlight.kt` | new: the sections above; `InFlight` holds the shared wait and one-request rule |
| `android/core/data/main/.../core/data/ComposerRepository.kt` | edited: `mentions` on `send` and `edit` |
| `android/core/data/main/.../core/data/DataModule.kt` | edited: the three `@Binds` |
| `android/core/data/test/.../core/data/groups/` | new: `GroupRepositoryTest`, `GroupLimitsTest`, `GroupMembersTest`, `MentionableTest`, `MentionTextTest`, `InviteSenderTest`, `JoinRequestRepositoryTest`, `NewGroupRepositoryTest`, `InFlightTest`, `GroupLogTest` |
| `android/core/data/test/.../core/data/ComposerRepositoryTest.kt` | edited: `mentionsReachTheCore` |
| `android/core/media/main/.../core/media/GroupPhotoMaker.kt` | new: "The group photo" |
| `android/core/media/src/androidTest/.../core/media/GroupPhotoMakerTest.kt` | new: the device test |
| `android/core/testing/main/.../core/testing/FakeCoreBridge.kt` and fakes | edited: the scripted answers and samples; new `FakeGroupRepository`, `FakeJoinRequestRepository`, `FakeNewGroupRepository` for part 2 |
| `android/core/samples/…` | edited: the sample groups (DESIGN §12 names only) |
| `docs/system-review/05-chat-info-groups-and-contacts.md`, `10-bridge-and-core.md` | edited: the new contract |
| `docs/changes/037-groups/build.md` | new, at the end |

### Order of work

1. **Model types** with their tests; `GroupLimits`, `GroupMembers` and `MentionText`, which need no bridge change.
2. **Bridge, slices A and E, before the fork:** `FfiGroup` from what the core keeps today (`creator` from
   `super_admins`, `created_at_s` always `None`), `LeaveGroup`, `GroupLeft` from the one pre-fork text, `SendText` and
   `EditText` mentions; their Rust tests; the generated bindings, `RealCoreBridge`'s arms, `GroupMappers`,
   `FakeCoreBridge`. Then `GroupRepository.group`, `leave`, `leaveAndDelete` and `ComposerRepository`'s mentions.
   This step is what spec "Slices" lets build before the fork.
3. **The fork pull request** ("Fork requirements"), after item 21's merges in the fork.
4. **The pointer move and the rest of the bridge, one checkpoint:** the remaining commands and events, `creator` and
   `created_at_s` from fork requirement 1, `GROUP_ERROR_TEXTS` in full, `GroupLeft` from the typed event (the
   pre-fork text path in `leave` is removed in the same commit), and their Rust and Kotlin tests.
5. **Slice B data:** `rename`, `describe`, `setPhoto`; `GroupPhotoMaker`.
6. **Slice C data:** `inviteLink`, `add`, `setPermission`, `changeMember`; `InviteSender`; `JoinRequestRepository`.
7. **Slice D data:** `NewGroupRepository`.
8. **System reviews 05 and 10** describe the new contract; "Decided while building" holds any departure.

Each step leaves `cargo test`, detekt and the unit tests passing. Nothing calls these repositories until part 2.

### Risks

- **Everything here is seen by other people** (spec "Risks and limits"): part 1 sends nothing the owner can reach;
  the fork's tests run on mocked clients; the only real run in part 1 is none. Part 2's hands-on run is in the test
  group only.
- **The create request's new options** are the library's own setters, not yet used by the core; if WhatsApp refuses a
  create with them, every New group fails. Noticed by the fork's hands-on check before the pointer moves: one test
  group made on the owner's phone from a debug build with a timer and Invite via link on, then deleted (only the
  test contact in it; the owner is told before the run). If it fails, the builder stops and asks the owner.
- **`set_member_link_mode` goes through WhatsApp's newer request kind** (the library's MEX path) and may be refused
  for some accounts. Noticed by the same hands-on check (the switch turned on and off in the test group); if refused,
  the switch is left out and the builder asks the owner.
- **Join requests can't be tried hands-on** without a second person asking to join (spec "Risks and limits"); the
  fork's tests and the fake core carry them, and build.md lists them as not checked unless the owner names a second
  number for a run.
- **Big groups cross the bridge in every chat update:** a 1,024-member group's `members` and `admins` lists cross each
  time the group changes. `members` already does (change 016); `admins` adds at most the same. Measured in part 2's
  hands-on look (AC-25).
- **Fork order:** every fork pull request of items 13 to 21 and 23 touches `backend.rs`'s command and event lists and
  `worker.rs`'s `handle_command`; item 23's also touches the `GroupUpdate` arm and `GroupEdited`'s timer path, which
  fork requirement 4 changes. Item 21's goes first; this one is cut after it; item 23's rebases on this one; items 25's
  command part rebases on whichever merged last (spec "Concerns").

### Proof

Rows marked "(data)" have a screen half that part 2 shows; this part shows the rest.

| Criterion | Shown by |
|---|---|
| AC-2 (data) | `group_chats_carry_their_details`; `GroupRepositoryTest.detailsFollowTheChat` (each permission flag; the creator and created time, known and not) |
| AC-3 (data) | `GroupMembersTest` |
| AC-5 (data) | `GroupRepositoryTest`: promote, demote, remove, each failure kind, two calls one request, not connected sends nothing |
| AC-6 (data) | `GroupRepositoryTest`: leave works, fails, not connected; leave and delete with the delete failing; the pre-fork path (step 2) and the typed path (step 4) |
| AC-7 (data) | `GroupLimitsTest`; `GroupRepositoryTest`: rename and describe, accepted, refused, each failure, nothing to change answered |
| AC-8 (data) | `GroupPhotoMakerTest` (device); `GroupRepositoryTest`: set and remove, each failure |
| AC-9 (data) | `GroupRepositoryTest`: add two, all added, one refused for each reason, the group full, current members not sent |
| AC-10 (data) | `GroupRepositoryTest`: each permission on and off, works and fails; share link through the fork |
| AC-11 (data) | `GroupRepositoryTest`: link got, reset, each failure; `GroupLogTest`: no link in any log line; `GroupsTest`: `InviteLink` prints no value |
| AC-12 (data) | `InviteSenderTest`; `invitable` cases |
| AC-13 (data) | `JoinRequestRepositoryTest`; the fork's join request tests |
| AC-16 (data) | `NewGroupRepositoryTest`; the fork's `create_sends_the_settings` and `a_new_group_files_its_timer` |
| AC-19 (data) | `MentionTextTest`, `ComposerRepositoryTest.mentionsReachTheCore`, `group_commands_reach_the_core` |
| AC-20 (data) | `GroupRepositoryTest.detailsFollowTheChat` with a rename, a new admin and the owner removed arriving from the fake core |
| AC-22 | the five bridge tests |
| AC-23 | the fork's tests under "Fork requirements" |
| AC-24 (data) | `GroupsTest`, `GroupLogTest`, `group_debug_hides_everything` |
| AC-25 (data) | the 16 ms speed test in `GroupMembersTest` and `MentionableTest` |

AC-1, AC-4, AC-14, AC-15, AC-17, AC-18, AC-21, AC-26, AC-27 and AC-28 are part 2's.

### Commands

The core and its bindings: `.\scripts\wsl-build-core.ps1`; the bridge, `cargo fmt --all --check`, `cargo clippy
--locked --all-targets -- -D warnings`, `cargo test --locked`; the fork, `cargo test --locked --no-default-features
--features core` in its clone; then module first (`:core:model`, `:core:bridge`, `:core:testing`, `:core:data`,
`:core:media`: compile, detekt, unit tests), then `spotlessCheck detekt lint test verifyRoborazziDebug`. The device
test `GroupPhotoMakerTest` runs through `.\scripts\phone-tests.ps1` (the owner is told first; the phone is offline
for about 3 minutes).

**Hands-on:** part 1 changes nothing on screen. The fork's check under "Risks" uses the test group with only the test
contact (its name and number stay out of the repo) and ends with the group deleted.

### Part 2 (outline; detailed after steps 3a and 3b merge)

- **Where the screens live:** group info, Edit group, Group permissions, Invite via link, Pending requests, Add
  members, the member sheet and its dialogs in `:feature:chatinfo` beside item 21's contact info; New group's two
  steps in `:feature:chats` beside New chat; the mention popup in `:feature:conversation`'s composer.
- **View models:** `GroupInfoViewModel` (details, members, search, requests count, leave), `EditGroupViewModel`
  (fields, touched-field rule, photo), `GroupPermissionsViewModel`, `InviteLinkViewModel` (the link held only while
  open), `JoinRequestsViewModel`, `AddMembersViewModel`, `NewGroupViewModel` (both steps, the discard rule, the late
  group), and the composer's mention state (spans, the one-unit backspace, paste as plain text).
- **The photo:** item 13's picker, camera and crop editor locked square, then `GroupPhotoMaker`.
- **Copy link:** the clip marked sensitive (`ClipDescription.EXTRA_IS_SENSITIVE`), "Link copied" below Android 13.
- **Strings, screenshots and UI tests** for every word and AC above, against DESIGN GroupInfo, GroupPerms,
  NewGroupMembers, NewGroupDetails, ConvGroup and ComposerReply (light, dark, right to left, 200 % text), the screens
  with no design reviewed by the owner, and AC-28's hands-on run in the test group.

### Rejected alternatives

- **Columns for the created time and creator:** a migration for two values the group settings JSON can carry with
  `serde(default)`.
- **Replacing the core's `Error` texts with the typed events:** ZapFast desktop shows those texts; keeping them and
  dropping them in the bridge leaves the desktop unchanged.
- **The app working out who may edit, add or share:** the core's `can_*` rules already decide; the bridge carries their
  answers.
- **Setting all five permissions after creating:** the owner chose the create request for three (spec question 6).
- **Sending the photo after creating from the app:** the core already sends a staged photo right after the group is
  made (`group_created`), so the app passes a path.
- **A counter of join requests kept between visits:** the spec keeps none.

## Concerns

- **Overlaps** (2026-12-24): items 13, 15, 17 and 21's pieces are reused as they are ("What part 1 needs"); item 21's
  `SharedRepository` serves group info's media row. Item 23 adds group info's Disappearing and Lock chat rows and
  reuses New group's timer choices and this plan's `GroupFailure`; its fork change rebases on this one ("Risks", fork
  order). Item 11's edit gains mentions through `ComposerRepository.edit`. Item 31 adds Voice and Video. No other
  item's documents are edited here.
- **DESIGN §11** (spec "Concerns"): the matching lines for ComposerReply, GroupInfo, GroupPerms and NewGroupDetails
  are edited in this pull request (owner, 2026-12-24, question 3).

## Questions for the owner

1. **People New group could not add.** WhatsApp's create answer says who was not added but not why, unlike adding
   to an existing group. List them all under "Their privacy settings don't let you add them", with Invite via link?
   Recommendation: yes; a brand-new group cannot be full or have someone who just left it, so privacy is the only
   reason left.
   **Answer (owner, 2026-12-24):** yes.
2. **Turning approval off with requests waiting.** The spec says the fork's tests confirm that WhatsApp then adds
   everyone waiting, but that is WhatsApp's server behaviour, which a unit test cannot show. Keep the "Turn off
   approval?" dialog, and check it only in a hands-on run where you name a second number to ask to join (build.md
   lists it as not checked otherwise)? Recommendation: yes; WhatsApp's own app shows the same warning.
   **Answer (owner, 2026-12-24):** yes.
3. **DESIGN §11 edits.** Add to this pull request the DESIGN §11 lines the spec's "Concerns" names: GroupInfo without
   Voice and Video until item 31, numbers under unsaved members, and the Media, Starred, Notifications, Pending
   requests and Exit rows; GroupPerms with "Invite via link" and no link card; NewGroupDetails with the photo sheet;
   ComposerReply with 4 rows? Recommendation: yes, so part 2's screenshots are checked against what was decided.
   **Answer (owner, 2026-12-24):** yes; the lines are in DESIGN §11 in this pull request.
4. **EGM review.** Run the EGM review on this plan before you agree to it? Recommendation: run it, as for the spec.
   **Answer (owner, 2026-12-24):** yes.

## Decided while building

None.
