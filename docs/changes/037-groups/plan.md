# Plan: groups

**Status:** Agreed (owner, 2026-12-24)
**Triage:** [TR-065](../../triage.md) · **Spec:** [spec.md](spec.md) · **Branch:** `feature/groups-data` from `main`;
part 2 on `feature/groups-screens` (see "Two parts")
**EGM review:** plan 2026-12-24: 6 blocker, 19 major, 32 nit; 55 fixed, 0 contested, 0 escalated, 2 declined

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
  mentions (E). Nothing on screen changes, nothing the owner can reach sends a new command, and part 1 has no
  real run on the owner's account ("Risks").
- **Part 2, outline below, detailed after steps 3a and 3b merge:** the screens, view models, strings, navigation and
  hands-on runs. It goes back to the owner for agreement before it is built.
- **When building starts:** after the UI overhaul is done and the items below have merged, in the owner's own Claude
  Code session; nothing is built in this environment (owner, 2026-12-22).

### What part 1 needs from items 10, 13, 15, 17 and 21

They must be merged before this item is built; this plan adds none of their pieces. If one of them is not merged
when building starts, the builder stops and asks the owner.

- **Item 10** ([change 018](../018-composer/spec.md), merged): `ComposerRepository.send` and `edit`
  (`core/data/ComposerRepository.kt` 38-40, 137-143), which gain a `mentions` parameter here.
- **Item 13** ([plan 028](../028-media-send/plan.md), agreed): `PhotoEdit(quarterTurns, crop: CropRect?)` and the
  photo preparation steps 3, 4 and 6 ("Photo preparation"), which the group photo reuses; the crop editor itself is part
  2's.
- **Item 15** ([plan 030](../030-share-and-links/plan.md), agreed): `FfiCommand::EnsureChat` and `CoreBridge.known`
  (`KnownChat`), for the invite messages.
- **Item 17** ([plan 032](../032-chat-list-actions/plan.md), agreed): `FfiCommand::DeleteChat`,
  `ChatActionRepository.delete` and `outcomes` (Exit and delete, Delete group) and `mute` (Notifications);
  `ChatRepository.chat(id)`.
- **Item 21** ([plan 036](../036-contacts-and-new-chat/plan.md), agreed): `ContactOrder`, `ChatSearch.matchesWords`,
  `ContactRepository.saved`, `Numbers` and `NumberCheck` (New group's typed number), `ChatStarter` (Message {first
  name}, the invite messages), `AvatarRepository` (member and group photos; a group's photo is asked for by the group's
  id as any other), and `SharedRepository` (group info's media row). `Names.member` (`core/data/Names.kt`) already
  exists.

### Fork requirements

One fork pull request on `Mrunal-Shah7/zapfast`, branch `android-core`, made by the owner from their computer
(CLAUDE.md: changes to the core go in the fork's clone, `~/src/zapfast-fork`, by pull request inside the fork;
"Bundle core changes": this is the item's only fork change). It is cut after item 21's fork pull request merges (spec
"Concerns", "Fork order"). This repository then moves its submodule pointer once, in step 4's pull request. Paths are
in `core/zapfast/src/` at `f3e6f0b`; `worker.rs` is `backend/worker.rs`, `worker/group_admin.rs` is
`backend/worker/group_admin.rs`, `worker/new_group.rs` is `backend/worker/new_group.rs`, `worker/disappearing.rs`
is `backend/worker/disappearing.rs`, and `group_admin.rs` alone is `src/group_admin.rs` (the `Permission`, `Failure`
and `Refusal` types). The library is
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
     JSON `f3e6f0b` writes both read with `None`). `metadata_reads_as_permissions_and_admins` (group_admin.rs 586),
     which compares a whole `GroupSettings` literal, gains the two fields.
2. **The "share link" permission** (intent question 3).
   - `src/group_admin.rs`, `Permission`: a fifth variant `ShareLink`, kept out of `ALL`, so ZapFast desktop's Group
     permissions panel (`src/ui/info.rs`, which draws every entry of `ALL`) and its demo tests stay as they are.
     `kind()` "share link"; `value(chat)` reads `chat.group_settings.members_share_link`; the `label` and
     `description` arms, which the exhaustive matches need, return plain English ("Invite via link", "Let members
     see and share the group's invite link") without `gettext`, since the desktop never shows them, so no catalog
     entry is added.
   - `worker/group_admin.rs`, `set_group_permission` (128): `ShareLink` calls
     `client.groups().set_member_link_mode(&jid, if members { MemberLinkMode::AllMemberLink } else {
     MemberLinkMode::AdminLink })`; on success the stored settings' `members_share_link` is set and the chat emitted,
     as `AddMembers` does today; its failure goes through `failure_of` like the rest.
   - Tests: `share_link_sets_the_member_link_mode` (the library call made with each mode; the settings saved on success,
     unchanged on each failure), and `ShareLink` round-trips through `kind()` while `Permission::ALL` still holds the
     desktop's four.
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
     `ParticipantChangeResponse` to `MemberAnswer { id, error }` (its `error` code as text, `None` when `is_ok`). Each
     starts through the existing `group_link` helper, so no client emits `Err(Failure::Offline)` and an id that is
     not a group emits `Err(Failure::Failed)`, at once. Errors go through `failure_of`.
     After an approve with at least one accepted, `request_group_info(&chat, true)`, so the new members land.
   - `worker.rs`, the `GroupUpdate` arm (4598-4710): for `CreatedMembershipRequests`, `RevokedMembershipRequests` and
     `MembershipApprovalRequest`, emit `JoinRequestsChanged { chat }` before the arm's closing
     `request_group_info`.
   - The private-content gate in `emit()`: `JoinRequests` and `JoinRequestsAnswered` carry people's ids, so both
     join the list held back while `!privacy_ready`, as item 21's `About` does. `requests()` then stays `null`, and
     `answer` ends at its 30-second wait.
   - Tests: `join_requests_keep_whatsapps_order` (the worker does not sort; the app does),
     `join_requests_without_a_client_report_offline`, `answering_maps_each_person` (one accepted, one with an error),
     `an_approval_refreshes_the_group`, `request_notifications_say_requests_changed` (each of the three actions emits
     `JoinRequestsChanged`; another action does not), `join_requests_wait_for_privacy`.
4. **Typed answers for edits and leaving** (spec question 1).
   - `worker/group_admin.rs`, `failure_of` (509) becomes `pub(super)`, as `settings_of` is, so `worker.rs` and
     `worker/disappearing.rs` can call it.
   - `backend.rs` `GroupEdited` (773): its `result` becomes `Result<(), crate::group_admin::Failure>`. Its four senders
     map the library's error through `failure_of` instead of `to_string()`: the spawns in `set_group_name`,
     `set_group_description` and `set_group_picture` (worker.rs 9586-9725), and the group timer spawn in
     `worker/disappearing.rs` (83-95). `group_edit_refused` is deleted; `group_edited`'s refused branch reads
     `matches!(failure, Failure::Refused)`, so the desktop's texts, the timer's "Only admins can change disappearing
     messages." included, are chosen as today.
   - `backend.rs` events, beside `GroupSaving` (1697): `GroupChanged { chat: ChatId, change: GroupChange, result:
     Result<(), Failure> }` with `pub enum GroupChange { Name, Description, Picture, PictureRemoved }`, and
     `GroupLeft { chat: ChatId, result: Result<(), Failure> }`.
   - `group_edited` (9727): `GroupEdit::Name`, `Description` and `Picture { removed: false }` emit `GroupChanged` with
     `Name`, `Description` and `Picture`, and `Picture { removed: true }` with `PictureRemoved`, each with the result,
     after what it does today. `Timer` emits nothing new; item 23's fork change adds its event on top of this one.
   - The early returns that send nothing today answer too, so the app never waits on silence. `set_group_name` and
     `set_group_description`: nothing to change emits `Ok(())`; a chat not in the archive, or a name or description
     over the limit, emits `Err(Failed)`; no client or jid emits `Err(Offline)`; `may_edit_group` false emits
     `Err(Refused)`. `set_group_picture` the same for its refused and offline returns, as `Picture` or
     `PictureRemoved` by whether a picture was given. The callers emit these, not `may_edit_group`, which desktop
     `PickGroupPicture` also calls and which stays as it is.
   - Left silent on purpose: a `GroupEdited` that belongs to a session that has since ended (the `GroupEdited` arm's
     session check). It follows a reconnect, and the app's 30-second wait ends it as `Timeout`.
   - `group_created` (new_group.rs 143): a staged photo it cannot read emits `GroupChanged { change: Picture, result:
     Err(Failed) }`, so a new group's photo always answers. Its photo answers come before `GroupCreated`, because
     `group_created` calls `set_group_picture` first; the app collects from before it sends ("New group").
   - `leave_group` (9809): the group branch keeps the library's `GroupError` instead of `to_string()` (the channel
     branch is unchanged). For a group, `GroupLeft { result: Ok(()) }` after `finish_leave`, `Err(Offline)` on the
     no-client return and `Err(failure_of(&error))` on failure, each after today's events. A chat that is neither a
     group nor a channel still returns silently; the app never sends `LeaveGroup` for one.
   - **The desktop keeps its words:** every `Event::Error` these functions emit today stays, so ZapFast desktop's
     toasts are unchanged; the bridge drops those texts ("Bridge contract"). `src/app.rs`'s event match gets an arm
     that ignores `GroupChanged`, `GroupLeft`, `JoinRequests`, `JoinRequestsAnswered` and `JoinRequestsChanged` if it
     has no catch-all; any other exhaustive match the compiler names gets the same.
   - New tests: `edits_answer_with_their_result` (each change, accepted and each failure, the photo removed included),
     `an_edit_with_nothing_to_change_answers`, `an_edit_not_allowed_answers_refused`, `an_edit_offline_answers_offline`,
     `an_edit_of_an_unknown_chat_answers_failed`, `leaving_answers` (accepted, offline, refused).
   - Existing tests that change: those that build `Command::GroupEdited { result: Err("…".into()) }` (worker.rs
     20328-20611, `worker/disappearing.rs` 1225 and 1268) take `Failure` values instead (`Failure::Refused` where the
     text was a 403) and keep their assertions on the desktop's texts; `refused_group_edits_are_told_from_failures`
     (worker.rs 20622), which tests `group_edit_refused`, is deleted with it.
5. **Settings in the create request** (spec question 6).
   - `backend.rs` `CreateGroup` (728) gains `expiration: u32` (seconds, 0 for off), `members_add: bool`,
     `members_share_link: bool` and `approval: bool`; `worker.rs`'s `CreateGroup` arm (8263) passes them on.
   - `create_group`: `GroupCreateOptions::new(subject)` adds `.with_ephemeral_expiration(expiration)`,
     `.with_member_add_mode(if members_add { AllMemberAdd } else { AdminAdd })`, `.with_member_link_mode(if
     members_share_link { AllMemberLink } else { AdminLink })`, the library's setters (`wacore/src/iq/groups.rs`
     312-359), and, since the library has no setter for approval, `options.membership_approval_mode =
     Some(approval_mode(approval))` (the public field, with the core's existing `approval_mode` helper,
     `worker/group_admin.rs` 500).
   - `CreatedGroup` (1756) gains `expiration: u32`, from the confirmed metadata's `ephemeral` (its expiration, 0 when
     none), else the requested one; `group_created` (new_group.rs 143) files it with `archive.set_ephemeral(chat,
     expiration, created_at)` before it emits the chat.
   - The desktop's `CreateGroup` (`src/app.rs` 10172, its test at 19852, `src/demo.rs` 10865 and 10998) passes 0,
     `true`, `false`, `false`: the library's defaults, so the desktop's groups come out as today.
   - Existing literals that gain the new fields: the test helper `create()` (new_group.rs 335) and
     `a_created_group_is_filed_ready_to_open` (382), which build `CreateGroup` and `CreatedGroup`.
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
  chat that is not a group. Its `Debug` adds `.field("group", &self.group.is_some())`. No new field gets
  `#[uniffi(default)]` (the crate uses none), so every positional caller is edited: `RealCoreBridgeTest.kt` 286 and
  510 (`FfiChat`), `tests.rs` 1301, 1325, 1369, 1780 and 1789 (`SendText`, `EditText`) and
  `ComposerRepositoryTest.kt` 55-56.
- **`FfiGroup`:** `description: String`, `may_edit_info: bool`, `may_add: bool`, `may_share_link: bool`,
  `may_manage: bool`, `may_mention_everyone: bool` (the core's `can_edit_info`, `can_add_members`,
  `can_share_invite_link`, `can_manage_group`, `can_mention_everyone`, `model.rs` 463-516, so the app never
  recomputes a rule), `info_locked: bool`, `announce: bool`, `members_add: bool`, `members_share_link: bool`,
  `approval: bool` (the switches as they stand, for Group permissions), `admins: Vec<String>`, `creator:
  Option<String>` (fork requirement 1; before it, the first of `super_admins`), `created_at_s: Option<i64>`,
  `settings_known: bool`. `Debug` prints the flags and `admins.len()` only.
- **Before the core has read the group** (`model.rs` 293-308 keep these as `None`): `description` is
  `group_description.unwrap_or_default()`; `info_locked` is `unwrap_or(true)`; `settings_known` is
  `group_settings.is_some()`, and while it is false the four switches are `false` and `admins` is empty. The `may_*`
  flags come from the core's rules, which already answer false while settings are unknown.
- **Enums:** `FfiGroupFailure { Offline, Timeout, Refused, RateLimited, Failed }` (the core's `group_admin::Failure`);
  `FfiAddRefusal { Privacy, RecentlyLeft, Full, Other }` (`FfiRefusal` is the send refusal, api.rs 339);
  `FfiGroupPermission { EditInfo, SendMessages, AddMembers, ShareLink, ApproveMembers }`; `FfiMemberChange { Promote,
  Demote, Remove }`; `FfiGroupChange { Name, Description, Photo, PhotoRemoved }` (the core's `Picture` and
  `PictureRemoved`); `FfiCreateFailure { Offline, Timeout, Refused, RateLimited, NotAccepted, Failed }` (the core's
  `NoName`, `NameTooLong` and `NoMembers`, which the app never sends, map to `NotAccepted`).
- **Records:** `FfiRefused { id: String, reason: FfiAddRefusal }`; `FfiJoinRequest { id: String, asked_at_s:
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
    (70, 77). Every existing literal gains an empty list (the callers named under `FfiChat`).
  - Kotlin gets the `u64` request id and `u32` timer as `ULong` and `UInt`; `NewGroupRepository` converts with
    `toULong()` and `toUInt()`, and neither value is ever negative ("New group").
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
- **`map.rs`, commands:** the commands above; `exposed` (89) adds them, the fork's internal `JoinRequestsRead` and
  `JoinRequestsDone` join its `false` arm, and its doc list names change 037. The core's `group_admin::Refusal` is
  imported as `AddRefusal`, since map.rs already imports `backend::Refusal`.
- **`map.rs`, events:** each core event above to its bridge event (`Ok` to `failure: None`); `GroupInviteLink`,
  `GroupMembersAdded`, `GroupPermissionSaved`, `GroupMemberChanged` and `GroupCreated`, which are `=> None` today, move
  out of that arm. The invite link crosses only as `link`, from `InviteLink::as_str`.
- **`chats.rs`:** `chat()` (26) fills `group` for `ChatKind::Group` from the core's `Chat`.
- **`chats.rs`, `GROUP_ERROR_TEXTS`:** the `Event::Error` texts that fork requirement 4 answers with a typed event
  ("Connect to WhatsApp to change the group's name.", "…description.", "…photo.", "Only admins can change this
  group's name and photo.", "Could not rename the group.", "Could not change the group's description.", "Could not
  change the group's photo.", "Could not remove the group's photo.", "Could not leave the group.", and the two
  "A group … can have at most" texts by their start) map to `None`, so no English text reaches the app beside the
  typed answer. The list arrives in step 4 with the pointer move; in step 2 there is none, and the texts reach the
  app as they do today.
- **Tests** (`tests.rs`):
  - `group_chats_carry_their_details` (an admin, a member when only admins edit, the creator known and not, a group
    not read yet, `may_mention_everyone` at 32 and 33 members as the core decides it, a 1:1 with `None`);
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
- **`GroupDetails`** mirrors `FfiGroup`: `settingsKnown`, `description`, `mayEditInfo`, `mayAdd`, `mayShareLink`,
  `mayManage`, `mayMentionEveryone`, `infoLocked`, `announce`, `membersAdd`, `membersShareLink`, `approval`, `admins:
  Set<String>`, `creator: String?`, `createdAtMs: Long?`.
- **Enums:** `GroupFailure { NotConnected, Timeout, Refused, RateLimited, Failed }` (the bridge's `Offline` is the
  model's `NotConnected`, as item 17's names it); `AddRefusal` (`Refusal` is the send refusal, `Composer.kt` 11),
  `GroupPermission`, `MemberChange` and `GroupChange` as the bridge's; `CreateFailure` as the bridge's, with its
  `Offline` named `NotConnected` here too.
- **`InviteLink(value: String)`**, a class with `toString() = "InviteLink"` (no data class, so its value never prints);
  **`JoinRequest(person: String, askedAtMs: Long?)`**; **`Refused(person: String, reason: AddRefusal)`**.
- **`GroupEvent`**, a sealed interface with one class per bridge event (`Changed`, `Left`, `Link`, `MembersAdded`,
  `PermissionSaved`, `MemberChanged`, `Created`, `Requests`, `RequestsAnswered`, `RequestsChanged`).
- **Outcomes the repositories return:** `GroupOutcome` (`Done`, `Failed(failure)`); `LinkOutcome` (`Got(link)`,
  `Failed(failure)`); `AddOutcome` (`Added(added, refused)`, `Failed(failure)`); `RequestOutcome` (`Done`,
  `AlreadyAnswered`, `Failed(failure)`); `CreateOutcome` (`Made(chat, unadded, notSet: List<GroupSetting>)`,
  `NotMade(failure)`, `NoAnswer`) with `GroupSetting { EditInfo, SendMessages, Photo }`.
- **Types that live beside their functions in `:core:data`:** `Member` and `Mentionable` (`Everyone`,
  `Person(member: Member)`) in `GroupMembers.kt`; `MentionSpan`, `Encoded(text: String, ids: List<String>)` and
  `Decoded(shown: String, spans: List<MentionSpan>)` in `MentionText.kt`; `LeaveDelete` (`Deleted`,
  `LeftNotDeleted(failure: ChatFailure)`, `NotLeft(failure: GroupFailure)`) in `GroupRepository.kt`.

### Bridge flows (`CoreBridge`, `RealCoreBridge`)

- `CoreBridge` gains `val groupEvents: SharedFlow<GroupEvent>`. `RealCoreBridge` backs it with
  `MutableSharedFlow(extraBufferCapacity = CONVERSATION_BUFFER, onBufferOverflow = SUSPEND)`, as its conversation
  events; its `when (event)` (RealCoreBridge.kt 209-261, no `else`) gains the new arms, mapped in a new
  `GroupMappers.kt` beside `ConversationMappers.kt`.
- `FfiChat.toModel()` (RealCoreBridge.kt 367) maps `group`.
- `FakeCoreBridge` (`:core:testing`) gains `var groupAnswer: (FfiCommand) -> List<GroupEvent> = { emptyList() }`.
  `send` records the command as today, then emits the answer's events on `groupEvents` before it returns, so a
  repository that started listening after sending would miss them (this checks the rule in "The wait"). A test
  gives no answer with the default, and a late one with `emitGroup(event)` after advancing virtual time.
- The sample groups are in `:core:samples` (`SampleChats.kt`), and the fake and the screenshots read them: an admin
  group, a members-edit group, a left group, two join requests, and a group of 1,024 members (AC-25) named from
  DESIGN §12's names with a number after each ("Maya 17"), with made-up privacy ids (`sample-0017@lid`), so no
  real name or number is used.
- `RealCoreBridgeTest` gains `groupEventsArrive` (each event mapped) and `groupChatsCarryDetails`.

### The wait and the in-flight rule (`data/groups/InFlight.kt`, every repository below)

- **Connected** is `bridge.state.value == CoreState.Running(LinkStatus.Connected)`, as item 17 reads it. While not
  connected, a call sends nothing (spec: "nothing sent") and returns `Failed(NotConnected)` (`GroupOutcome`,
  `LinkOutcome`, `AddOutcome`, `RequestOutcome`), `NotMade(NotConnected)` (`create`) or `NotLeft(NotConnected)`
  (`leaveAndDelete`); `requests()` emits `null`.
- **The wait:** every group command waits 30 seconds for its answer (the spec's "no answer in time"; the same wait
  item 23 uses for its timer), then gives `Failed(Timeout)`; creating a group waits 60 seconds, since the core makes
  two requests (create, then reading the members back). A late answer after the wait is ignored by the waiter; the
  core still updates the chat, so the late answer shows there.
- **`class InFlight<K : Any>`:** `suspend fun <R> run(key: K, timeout: Duration, timedOut: R, events:
  Flow<GroupEvent>, send: () -> Unit, answer: (GroupEvent) -> R?): R`. Under a `Mutex`, a call whose key already
  waits gets that call's `Deferred` and awaits it (spec "Two taps"). Otherwise it starts collecting `events` with
  `CoroutineStart.UNDISPATCHED` before it calls `send`, so an answer emitted inside `send` is not lost; returns the
  first non-null `answer(event)`, or `timedOut` once `withTimeoutOrNull(timeout)` ends (so tests run on virtual
  time); and frees its key either way. Each repository holds one `InFlight` with its own key type.
- **Keys**, with the value in the key so that a different value sends again: rename (chat, name); describe (chat,
  text); photo (chat, removed or not); leave (chat); link (chat, reset); add (chat, the set of people); permission
  (chat, permission, members); member (chat, member, change); answer (chat, person, approve); create: any create while
  one waits (there is one New group screen at a time).
- `InFlightTest`: the same key twice sends once and both get the answer; another value sends again; an answer emitted
  inside `send` is caught; the wait ends at its timeout on virtual time with `timedOut`; the key is free after an
  answer and after a timeout.

### Group details and leaving (`data/groups/GroupRepository.kt`, slices A, B and C)

`interface GroupRepository`, `@Singleton class DefaultGroupRepository @Inject constructor(bridge: CoreBridge,
chats: ChatRepository, actions: ChatActionRepository)`, bound in `DataModule`:

- `fun group(chat: ChatId): Flow<ChatSummary?>`, from item 17's `ChatRepository.chat(id)`; the group's details are
  its `group`, live as the core re-reads the group (AC-20's data half).
- `suspend fun rename(chat, name: String): GroupOutcome`, `describe(chat, description: String)`, `setPhoto(chat, jpeg:
  ByteArray?)`, each sending its command and waiting for the matching `GroupEvent.Changed`: `Name`, `Description`,
  and `Photo` for a picture or `PhotoRemoved` for `null`. The name and description
  are trimmed and checked first against `GroupLimits` (below); over a limit or a blank name returns `Failed(Failed)`
  and sends nothing (the screens stop typing at the limit, so this is a guard).
- `suspend fun leave(chat): GroupOutcome`: sends `LeaveGroup` and waits for `GroupEvent.Left`.
- `suspend fun leaveAndDelete(chat): LeaveDelete` (spec "Leaving"): `leave` first; a failure gives `NotLeft(failure)`.
  Then it waits up to 30 seconds for `chats.chat(chat)` to show `left = true` and passes that summary to item 17's
  `actions.delete(listOf(summary))`. `Deleted` when the chat leaves `chats.chat(chat)` (it emits `null`) within item
  17's 60 seconds; `LeftNotDeleted(failure)` on a `ChatActionOutcome.Failed(Delete, failure, …)` for it, on
  `NotConnected` from `delete` (`ChatFailure.NotConnected`), or with `NotConfirmed` when neither comes in time.
- `suspend fun inviteLink(chat, reset: Boolean): LinkOutcome`, `add(chat, people: List<String>): AddOutcome`,
  `setPermission(chat, permission, members: Boolean): GroupOutcome`, `changeMember(chat, member, change):
  GroupOutcome`. `add` drops people already in the group before sending; when that leaves nobody, it returns
  `Added(emptyList(), emptyList())` and sends nothing.
- **Leaving before the fork:** until step 4 moves the pointer, the core sends no `GroupLeft`, and its "Could not
  leave the group." carries no chat id. `leave` then gives `Done` when the chat arrives with `left = true` and
  `Failed(Timeout)` when the 30 seconds end; the core's text still reaches the app as it does today. Step 4 removes
  this path (see "Order of work").
- **`GroupLimits`** (`data/groups/GroupLimits.kt`): `NAME = 100`, `DESCRIPTION = 2048`, `fun length(text: String):
  Int = text.codePointCount(0, text.length)` (code points, as the core's `chars().count()`); a test checks emoji,
  right-to-left text and the two limits (AC-7's data half).
- **The invite link is held nowhere:** `inviteLink` returns it to its caller and keeps no copy; nothing in the
  repository, its log or its state holds it after the call returns (spec "The invite link").

### The group photo (`core/media/GroupPhotoMaker.kt`, slices B and D)

`class GroupPhotoMaker @Inject constructor(@ApplicationContext context)`: `suspend fun make(source: String, edit:
PhotoEdit): ByteArray?`, on `Dispatchers.IO`:

1. Decode `source` (a content URI, or the camera's own file path, as item 13's `PhotoPreparer` takes it) through
   `ImageDecoder` with `ALLOCATOR_SOFTWARE` (a hardware bitmap cannot be turned or cropped on a `Canvas`) and a
   target size whose shorter side is at most 2,048 px.
2. Apply `edit` as item 13's "Photo preparation" step 4 (quarter turns, then the crop). The crop editor is
   locked square in part 2; if the result is not square, the centre square is taken.
3. Scale to at most 640 × 640 px (the core's `PROFILE_PICTURE_SIDE`) with filtering.
4. A picture with an alpha channel is drawn onto white first, as item 13's step 6, since JPEG has none.
5. `Bitmap.compress(JPEG, 85, …)`: a new JPEG from the pixels only, so no location, camera or other EXIF details go
   with it (spec "Editing").

`null` when the photo cannot be read. Edit group sends the bytes with `setPhoto`; New group writes them to a cache file
for the core ("New group"). Test: `GroupPhotoMakerTest` (device, run by `scripts\phone-tests.ps1` with the rest; the
owner is told first). The test makes its own 4,000 × 3,000 JPEG in the cache and sets GPS, make and model tags with
`ExifInterface.setAttribute` and `saveAttributes`; the result is 640 × 640 and its `ExifInterface` has none of them.
A quarter turn and a crop give the expected corner colours, and a half-transparent PNG comes out white, not black
(AC-8's data half).

### Group members (`data/groups/GroupMembers.kt`, slices A and E)

Plain functions, no state:

- `fun ordered(chat: ChatSummary, own: Set<String>, saved: List<SavedContact>, locale: Locale, names: Names):
  List<Member>` with `Member(id, name, number: String?, admin: Boolean, creator: Boolean, own: Boolean, saved:
  Boolean)`: "You" first, then admins, then the rest. Within each, saved members in the order of item 21's
  `ContactOrder.sections(saved members, locale)`, its sections joined in order, then people not saved by name. A
  saved member's number is its `SavedContact.number`; a member not saved with an `@s.whatsapp.net` id is numbered by
  item 21's `formatPhone`; a privacy id has none. The core already files each member under one canonical id
  (`group_members`, the phone-number id when known), so the list is the core's ids without repeats; the app merges
  no ids itself.
- `fun search(members: List<Member>, query: String): List<Member>`: item 21's `ChatSearch.matchesWords` on the name and
  digits on the number, as New chat's search.
- `fun mentionable(members: List<Member>, query: String, everyone: Boolean): List<Mentionable>`: the members but the
  owner, matched as the spec's "Who is listed"; `Mentionable.Everyone` first when `everyone` and the query is a prefix
  of "all" or "everyone" or empty.
- Tests: `GroupMembersTest` (order, admins, the creator, saved and not, privacy id only, a repeated id as one row,
  search by name, accents and digits, the empty query) and `MentionableTest` (prefixes, a space inside "Ada L",
  Everyone shown or not as `everyone` says, the owner left out). Speed (AC-25's data half): `ordered`, `search` and
  `mentionable` over the 1,024-member sample each finish in under 16 ms, the median of 20 runs after 5 warm-up
  runs. These tests run on Robolectric, as item 21's `ContactRepositoryTest`, because `formatPhone` reaches
  `PhoneNumberUtils`; the timed runs start after Robolectric is up.

### Mentions (`data/groups/MentionText.kt`, slice E)

The composer shows names; WhatsApp's text carries "@" and the person's user part (spec "Sending"). Plain functions:

- `data class MentionSpan(start: Int, end: Int, id: String)`: a mention in the shown text, `start` at its "@".
- `fun encode(shown: String, spans: List<MentionSpan>): Encoded(text, ids)`: each span's text replaced by "@" and the
  user part of its id (the part before "@" in the id), or "@all" for the everyone id `"mention-all"` (the core's
  `mentions::ALL_ID`, checked by the bridge test); `ids` in order, without repeats. Spans that no longer cover an "@"
  word (typed inside) are dropped by the composer before this call, so `encode` trusts its spans.
- `fun decode(text: String, mentions: List<MentionRef>, name: (String) -> String): Decoded(shown, spans)`: the
  reverse, for editing a sent message (item 11) and from the received mentions the message already carries; an "@…"
  with no matching mention stays plain text.
- `ComposerRepository.send` and `edit` gain `mentions: List<String> = emptyList()`, passed to `SendText` and
  `EditText`; `FakeComposerRepository`'s overrides (45, 51) add the parameter.
- Tests: `MentionTextTest` (two mentions and "@all" encoded; decode gives the names back; a removed span is not sent;
  a name with emoji and one right to left; the same person twice), `ComposerRepositoryTest` gains
  `mentionsReachTheCore` (AC-19's data half).

### The invite messages (`data/groups/InviteSender.kt`, slice C)

`class InviteSender @Inject constructor(starter: ChatStarter, composer: ComposerRepository)`: `suspend fun send(text:
String, people: List<String>): Int`:

- For each person, item 21's `ChatStarter` opens their chat (made on this device when missing, through item 15's
  `EnsureChat`, named by `Names.member(id)`). `send` expects `invitable`'s output; a person `ChatStarter` still
  cannot open is skipped.
- Then `composer.send(chat, text, quoteId = null, card = null)`: the same send path as any text (spec question 4). It
  returns the number of sends that went out (`send` returned true); a failed send is item 10's failed message in that
  chat.
- The text is built by the caller from the group name and the link; `InviteSender` neither logs nor keeps it.
- `fun invitable(refused: List<Refused>, known: List<KnownChat>): List<String>`: the people refused for privacy who
  can be messaged (spec: a privacy id only when a chat can be made for them).
- Test: `InviteSenderTest` on the fake core (three people, one send fails, one privacy id without a chat; one
  message each; no message leaves before `send` is called).

### Join requests (`data/groups/JoinRequestRepository.kt`, slice C)

`interface JoinRequestRepository`, `@Singleton class DefaultJoinRequestRepository @Inject constructor(bridge)`:

- `fun requests(chat: ChatId): Flow<List<JoinRequest>?>`: while collected, it follows `bridge.state`: each time the link
  becomes connected it sends `ListJoinRequests`, each time it stops being connected it emits `null`, and while connected
  it reads again on each `GroupEvent.RequestsChanged` for this chat; emits the list newest first (by `askedAtMs`,
  unknown last), or `null` while not connected or before the first answer, which group info reads as "leave the row
  out". A failed read emits `null` and is read again on the next change or the next collection. Nothing is cached
  between collections (spec: no count is kept).
- `suspend fun answer(chat, person, approve: Boolean): RequestOutcome`: sends `AnswerJoinRequests` for one person and
  waits for `RequestsAnswered`. Accepted gives `Done`. A per-person error rereads the list: if the person is gone,
  `AlreadyAnswered`; if still listed, `Failed(Failed)`. A whole-request failure gives `Failed(failure)`.
- Test: `JoinRequestRepositoryTest` on the fake core (0, 1, 3 requests in order; approve, reject; already answered;
  still listed after an error; a change while collected rereads; not connected emits `null` and sends nothing;
connecting while collected reads; losing the link emits `null`)
  (AC-13's data half).

### New group (`data/groups/NewGroupRepository.kt`, slice D)

`interface NewGroupRepository`, `@Singleton class DefaultNewGroupRepository @Inject constructor(bridge,
groups: GroupRepository, @ApplicationContext context, @ApplicationScope scope)`:

- `suspend fun create(group: NewGroup): CreateOutcome` with `NewGroup(name, members: List<String>, photo: ByteArray?,
  expirationS: Int, permissions: NewGroupPermissions)` and `NewGroupPermissions(editInfo = true, sendMessages = true,
  addMembers = true, shareLink = false, approval = false)`: the library's defaults for a new group (spec "Group
  permissions" under New group).
  1. The photo, when present, is written to `cacheDir/new-group/<random UUID>.jpg`; its path goes in `photo_path`.
  2. `CreateGroup` with a fresh `request` id (an `AtomicLong` that starts at `System.currentTimeMillis()`, so it is
     never negative), the name, members, timer, and `members_add`, `members_share_link`, `approval` from the
     permissions. It listens to `groupEvents` from before it sends, through `InFlight`, and keeps any
     `Changed(Photo)` that arrives before `Created`, since the core sets the photo first.
  3. Waits 60 seconds for `GroupEvent.Created` with this `request`.
  4. On a group: for `editInfo = false`, `groups.setPermission(chat, EditInfo, members = false)`, then for
     `sendMessages = false`, `SendMessages` the same; the two run in order, and each that fails joins `notSet`.
     When a photo was sent, the photo's answer is that chat's `Changed(Photo)`, kept from step 2 or waited for
     alongside the two calls (the same 30 seconds); a failure or no answer joins `notSet` as `Photo`. Returns
     `Made(chat, unadded, notSet)`.
  5. A failure gives `NotMade`; the wait running out gives `NoAnswer`.
  6. The cache file is deleted when `Created` or a failure arrives for its request, even after the wait ended,
     because the core reads it only then; any file left in `cacheDir/new-group/` is deleted when the repository is
     first made after the app starts.
- `val late: SharedFlow<CreateOutcome.Made>`: for a request whose wait ended, the repository keeps its
  `NewGroupPermissions` and photo flag and goes on listening on `scope` until that request's `Created` or failure.
  If `late.subscriptionCount.value > 0` when `Created` comes (a New group screen is still open), it applies step
  4's follow-ups and emits `Made`. With no collector it sends nothing: the group keeps WhatsApp's defaults for the
  two follow-up settings and appears in the list as the core files it (spec "No answer in time").
- Unadded people: the core's create answer says who was not added but not why; part 2 lists them under the privacy
  reason, with Invite via link (owner, 2026-12-24, question 1).
- Test: `NewGroupRepositoryTest` on the fake core (made; made with a timer, Invite via link on and Send messages off
  with the last failing; made with two not added; each `CreateFailure`; no answer then a late group, collected and
  not, with the follow-ups sent only when collected; the photo's answer arriving before `Created`; two calls send
  one request; the cache file kept past the wait and gone after the late answer; a leftover file deleted at start)
  (AC-16's data half).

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
| `rust/zapfast-ffi/src/tests.rs` | edited: the five tests above; the `SendText` and `EditText` literals gain `mentions` |
| `android/core/model/main/.../core/model/Groups.kt` | new: "The model types" |
| `android/core/model/main/.../core/model/ChatSummary.kt` | edited: `group` |
| `android/core/model/test/.../core/model/GroupsTest.kt` | new: each `toString` |
| `android/core/bridge/main/.../core/bridge/CoreBridge.kt`, `RealCoreBridge.kt` | edited: `groupEvents`, the new arms, `group` in `toModel` |
| `android/core/bridge/main/.../core/bridge/GroupMappers.kt` | new: the event and record mappers |
| `android/core/bridge/test/.../core/bridge/RealCoreBridgeTest.kt` | edited: the two tests above; the `FfiChat(…)` calls gain `group` |
| `android/core/data/main/.../core/data/groups/GroupRepository.kt`, `GroupLimits.kt`, `GroupMembers.kt`, `MentionText.kt`, `InviteSender.kt`, `JoinRequestRepository.kt`, `NewGroupRepository.kt`, `InFlight.kt` | new: the sections above; `InFlight` holds the shared wait and one-request rule |
| `android/core/data/main/.../core/data/ComposerRepository.kt` | edited: `mentions` on `send` and `edit` |
| `android/core/data/main/.../core/data/DataModule.kt` | edited: the three `@Binds` |
| `android/core/data/test/.../core/data/groups/` | new: `GroupRepositoryTest`, `GroupLimitsTest`, `GroupMembersTest`, `MentionableTest`, `MentionTextTest`, `InviteSenderTest`, `JoinRequestRepositoryTest`, `NewGroupRepositoryTest`, `InFlightTest`, `GroupLogTest` |
| `android/core/data/test/.../core/data/ComposerRepositoryTest.kt` | edited: `mentionsReachTheCore`; the `SendText` and `EditText` calls gain `mentions` |
| `android/core/media/main/.../core/media/GroupPhotoMaker.kt` | new: "The group photo" |
| `android/core/media/src/androidTest/.../core/media/GroupPhotoMakerTest.kt` | new: the device test |
| `android/core/testing/main/.../core/testing/FakeCoreBridge.kt` | edited: `groupEvents`, `groupAnswer`, `emitGroup` |
| `android/core/testing/main/.../core/testing/FakeComposerRepository.kt` | edited: `mentions` on `send` and `edit` |
| `android/core/testing/main/.../core/testing/FakeGroupRepository.kt`, `FakeJoinRequestRepository.kt`, `FakeNewGroupRepository.kt` | new: record each call; a map sets what each returns; for part 2 |
| `android/core/samples/main/.../core/samples/SampleChats.kt` | edited: the sample groups ("Bridge flows") |
| `docs/system-review/03-conversation-and-messaging.md` | edited: mentions on `send` and `edit`, `SendText` and `EditText` |
| `docs/system-review/05-chat-info-groups-and-contacts.md`, `10-platform.md` | edited: the new contract |
| `CLAUDE.md` | edited: the phone tests row counts `GroupPhotoMakerTest` |
| `docs/changes/037-groups/build.md` | new, at the end |

Migrations: none (fork requirement 1 rides in the `group_settings` JSON).

### Order of work

1. **Model types** with their tests; `GroupLimits`, `GroupMembers` and `MentionText`, which need no bridge change.
2. **Bridge, slices A and E, before the fork:** `FfiGroup` from what the core keeps today (`creator` from
   `super_admins`, `created_at_s` always `None`), `LeaveGroup` (leaving read from the chat's `left` flag), `SendText`
   and `EditText` mentions; their Rust tests; the generated bindings, `RealCoreBridge`'s arms, `GroupMappers`,
   `FakeCoreBridge`. Then `GroupRepository.group`, `leave`, `leaveAndDelete` and `ComposerRepository`'s mentions. This
   step is what spec "Slices" lets build before the fork.
3. **The fork pull request** ("Fork requirements"), after item 21's merges in the fork.
4. **The pointer move and the rest of the bridge, one checkpoint:** the remaining commands and events, `creator` and
   `created_at_s` from fork requirement 1, `GROUP_ERROR_TEXTS` in full, `GroupLeft` from the typed event (the
   pre-fork text path in `leave` is removed in the same commit), and their Rust and Kotlin tests.
5. **Slice B data:** `rename`, `describe`, `setPhoto`; `GroupPhotoMaker`.
6. **Slice C data:** `inviteLink`, `add`, `setPermission`, `changeMember`; `InviteSender`; `JoinRequestRepository`.
7. **Slice D data:** `NewGroupRepository`.
8. **System reviews 03, 05 and 10** describe the new contract; "Decided while building" holds any departure.

Each step leaves `cargo test`, detekt and the unit tests passing. Nothing calls these repositories until part 2.
Part 1 is two pull requests from `feature/groups-data`: steps 1 and 2, which can merge before the fork, and steps 4
to 8, which move the pointer once step 3's fork pull request has merged.

### Risks

- **What other people see** (spec "Risks and limits"): group changes are seen by the group's members, so part 1
  makes none on the owner's account. Its fork tests run on mocked clients, and no screen or debug entry sends the new
  commands, so part 1 has no real run. Part 2's hands-on run is in the test group only.
- **The create request's new options** are not yet used by the core; if WhatsApp refuses a create with them, every
  New group fails. **`set_member_link_mode`** goes through WhatsApp's newer request kind (the library's MEX path) and
  may be refused for some accounts. Part 1 has no screen to try either from, so both are first tried in part 2's
  hands-on run, in the test group, before New group's and Group permissions' screens merge. If either is refused, the
  builder stops and asks the owner whether to leave that setting out of the create request or the switch out of
  Group permissions. The pointer can move before then, because nothing reachable sends them.
- **Turning approval off with requests waiting:** WhatsApp's adding of everyone waiting is server behaviour a unit
  test cannot show. Part 2 keeps the "Turn off approval?" dialog; the behaviour is checked only in a hands-on run with
  a second number the owner names, and build.md lists it as not checked otherwise (owner, 2026-12-24, question 2).
- **Join requests can't be tried hands-on** without a second person asking to join (spec "Risks and limits"); the
  fork's tests and the fake core carry them, and build.md lists them as not checked unless the owner names a second
  number for a run.
- **Big groups cross the bridge in every chat update:** a 1,024-member group's `members` and `admins` lists cross each
  time the group changes. `members` already does (change 016); `admins` adds at most the same. Part 2's AC-25 look on
  the phone checks that scrolling and typing stay smooth.
- **Fork order:** every fork pull request of items 13 to 21 and 23 touches `backend.rs`'s command and event lists and
  `worker.rs`'s `handle_command`; item 23's also touches the `GroupUpdate` arm and `GroupEdited`'s timer path, which
  fork requirement 4 changes. Item 21's goes first; this one is cut after it; item 23's rebases on this one; item 25's
  command part rebases on whichever merged last (spec "Concerns").

Riskiest step: 4 (the pointer move, which brings in the fork's changed `GroupEdited` and the new events).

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

**Hands-on:** none in part 1, which changes nothing on screen ("Risks"). Part 2's run uses the test group with only
the test contact (its name and number stay out of the repo); the owner is told first.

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
