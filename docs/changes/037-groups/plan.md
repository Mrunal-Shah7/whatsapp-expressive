# Plan: groups

**Status:** Agreed (owner, 2026-12-24)
**Triage:** [TR-065](../../triage.md) · **Spec:** [spec.md](spec.md) · **Branch:** `feature/groups-data` from `main`;
part 2 on `feature/groups-info`, `feature/groups-admin` and `feature/groups-new` (see "Part 2: the screens")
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

### Part 2: the screens

**Status of part 2:** Draft. **EGM review of part 2:** not yet run. **Branches:** `feature/groups-info` (slices A
and E: group info, the member sheet, leaving, the header tap, mentions), then `feature/groups-admin` (slices B and C:
Edit group, the photo, Add members, Group permissions, the invite link and sheet, Pending requests), then
`feature/groups-new` (slice D: New group), each from `main` after the one before merges and after what it needs
("What part 2 needs from earlier work") has merged (part 2 question 1).

Checked against `main` at `53ccf5a` (the UI overhaul merged in PR 130; item 11 built; item 13's bridge merged in PR
140) and the core's `android-core` at `8cddfb9`. Line numbers are that `main`'s. Part 1 is agreed and not built, so
this part names its pieces as its agreed text does. Items 13, 17, 18 and 21 are not built either: item 13's part 2
is not written; the part 2s of items 17, 18 and 21 are open drafts ([PR
144](https://github.com/Mrunal-Shah7/whatsapp-expressive/pull/144), [PR
147](https://github.com/Mrunal-Shah7/whatsapp-expressive/pull/147), [PR
148](https://github.com/Mrunal-Shah7/whatsapp-expressive/pull/148)). This part uses the names those documents give and
is checked again against each as merged before building; a name that moved is corrected here first (part 2 question
2). Part 2 changes no bridge command and the core does not change again.

Folders:

| Short | Folder |
|---|---|
| `info/` | `android/feature/chatinfo/src/main/kotlin/com/xenostar/zapfast/feature/chatinfo/` |
| `chats/` | `android/feature/chats/src/main/kotlin/com/xenostar/zapfast/feature/chats/` |
| `conv/` | `android/feature/conversation/src/main/kotlin/com/xenostar/zapfast/feature/conversation/` |
| `ds/` | `android/core/designsystem/src/main/kotlin/com/xenostar/zapfast/core/designsystem/` |
| `shell/` | `android/app/src/main/kotlin/com/xenostar/zapfast/shell/` |
| `data/`, `model/`, `media/`, `testing/`, `samples/` | as in part 1 |

Tests are in the same module's `src/test/kotlin/`, same package path, on Robolectric, as `ChatsScreenTest` and
`ChatsScreenshotTest` are.

**Words of this part:** *the group* is the one whose group info is open; *the owner* is the account's owner, as in the
spec; *the picker* is the member picker that Add members and New group's step one share; *the popup* is the mention
popup; *a span* is part 1's `MentionSpan` in the composer's text.

#### What part 2 needs from earlier work

| From | Pieces this part uses | If it is not merged first |
|---|---|---|
| Part 1 (this plan) | `GroupRepository`, `GroupMembers`, `GroupLimits`, `MentionText`, `InviteSender`, `JoinRequestRepository`, `NewGroupRepository`, `GroupPhotoMaker`, the fakes and samples | Part 2 waits |
| Item 21 part 2 (PR 148) | `:feature:chatinfo`'s Hilt build file, `ContactInfoKey` and `openContactInfo`, `ChatMediaKey` and the media screen, `PhotoKey` and the photo view, `LocalAvatars` and `AvatarRequests`, `ZapSegmentedAction`, `ZapActionGroup`, `ZapCarousel`, `ZapFastScroller`, `ZapFabMenu`, the moved `MuteDialog` and `DeleteChatDialog`, the header tap in `TopBar`, the shell's `pendingSearch` and `notice`, New chat's top rows; part 1's `ContactRepository`, `ChatStarter`, `SharedRepository`, `NumberCheckFactory` | `feature/groups-info` waits; it is the base this part builds on |
| Item 17 part 2 (PR 144) | `ChatActionRepository` (`mute`, `delete`), `ChatRepository.chat(id)`, `ZapSubScreenBar`, `ZapTextFieldDefaults`, the snackbar rule ("one host per screen; a new notice dismisses the shown one") | `feature/groups-info` waits |
| Item 18 part 2 (PR 147) | `ZapMenu`, `ZapSearchField`, `openStarred(chat)`, in-chat search started through `pendingSearch` | `feature/groups-info` waits |
| Item 13 part 2 (not written) | the photo picker and camera launchers, the crop editor with a square lock | `feature/groups-admin` waits for it; New group's photo too (part 2 question 3) |
| Item 15 | the number check words that New chat reuses | already in item 21's part 2 |

#### Files that change, part 2

Migrations: none. Libraries: none new (Coil comes with item 21's part 2). Icons: `group`, `groups`, `logout`,
`person_remove`, `add_moderator`, `remove_moderator` added to `ds/../tools/fetch-assets.mjs`'s `ICONS` (18-33), its
count guard (46) and `IconsTest` (30) moved up by six, `ZapIcons.kt` regenerated (the script needs the network).

| File | PR | Change |
|---|---|---|
| `ds/component/MentionPopup.kt` | info | new: `ZapMentionPopup` ("New components, part 2") |
| `ds/component/Composer.kt` | info | edited: `ComposerPill` gains `visualTransformation: VisualTransformation = VisualTransformation.None` and `popup: (@Composable () -> Unit)? = null`, drawn above the reply card |
| `ds/component/SensitiveCopy.kt` | admin | new: `copySensitive(context, label, text): Boolean`, moved from `feature/onboarding/…/link/CopyCode.kt` (part 2 question 6) |
| `ds/expressive/SwitchRow.kt` | admin | new: `ZapSwitchRow` |
| `ds/component/CountedField.kt` | admin | new: `ZapCountedField` |
| `ds/expressive/LargeFab.kt` | admin | new: `ZapLargeFab` |
| `ds/component/ChipRow.kt` | admin | new: `ZapChipRow` of removable avatar chips |
| `android/core/designsystem/src/main/res/values/strings.xml` | info, admin | edited: `ds_mention_suggestions`, `ds_mention_row`, `ds_remove_chip`, `ds_counter` |
| `feature/onboarding/…/link/CopyCode.kt`, `RoutesTest.kt` | admin | edited: call the moved `copySensitive`; its test moves to `SensitiveCopyTest` in `core:designsystem` |
| `data/groups/GroupPhotos.kt` | admin | new: `GroupPhotos` ("The photo") |
| `data/DataModule.kt` | admin | edited: binds `GroupPhotos` |
| `testing/FakeGroupPhotos.kt` | admin | new |
| `android/core/data/build.gradle.kts` | admin | edited: `implementation(project(":core:media"))`, unless item 13 added it |
| `shell/MainShell.kt` | each | edited: the keys, opens and slots ("The shell") |
| `shell/ScopedViewModels.kt` | admin | new: the overlay's view model scope ("The shell") |
| `info/group/GroupInfoViewModel.kt`, `GroupInfoScreen.kt`, `GroupInfoUiState.kt`, `GroupInfoRows.kt`, `MemberSheet.kt`, `LeaveDialogs.kt` | info | new |
| `info/group/edit/EditGroupViewModel.kt`, `EditGroupScreen.kt`, `PhotoSheet.kt` | admin | new |
| `info/group/perms/GroupPermissionsViewModel.kt`, `GroupPermissionsScreen.kt`, `PermissionRows.kt` | admin | new; `PermissionRows` is shared with New group |
| `info/group/link/InviteLinkViewModel.kt`, `InviteLinkScreen.kt` | admin | new |
| `info/group/invite/RefusedDialog.kt`, `InviteSheet.kt`, `InviteViewModel.kt` | admin | new |
| `info/group/requests/JoinRequestsViewModel.kt`, `JoinRequestsScreen.kt` | admin | new |
| `info/picker/MemberPicker.kt`, `PickerState.kt` | admin | new: the picker, used by Add members and New group |
| `info/group/add/AddMembersViewModel.kt`, `AddMembersScreen.kt` | admin | new |
| `info/newgroup/NewGroupViewModel.kt`, `NewGroupScreen.kt`, `NewGroupDetails.kt`, `NewGroupUiState.kt` | new | new |
| `android/feature/chatinfo/src/main/res/values/strings.xml` | each | edited: the `group_`, `newgroup_` and `picker_` words ("Words, part 2") |
| `chats/ChatsScreen.kt` | new | edited: the menu's New group item; `ChatsRoute` gains `onNewGroup` |
| `chats/newchat/NewChatScreen.kt`, `NewChatRows.kt` | new | edited: the New group row above New contact; `NewChatExits` gains `onNewGroup` |
| `android/feature/chats/src/main/res/values/strings.xml` | new | edited: `chats_new_group` |
| `conv/TopBar.kt` | info | edited: the header tap in a group |
| `conv/mention/MentionEditing.kt`, `MentionHighlight.kt` | info | new ("Mentions in the composer") |
| `conv/ComposerUi.kt`, `conv/ComposerController.kt`, `conv/Composer.kt` | info | edited: spans, the popup state, send and edit with mentions |
| `conv/ConversationViewModel.kt`, `conv/ConversationScreen.kt` | info | edited: the group's members for the popup; `ConversationExits.onOpenGroupInfo`; the popup's place |
| `android/feature/conversation/src/main/res/values/strings.xml` | info | edited: `conv_group_info`, `conv_mention_everyone` |
| `samples/SampleGroups.kt` | info | new: screen states over part 1's sample groups |
| `app/src/debug/kotlin/com/xenostar/zapfast/sample/SamplePages.kt` | each | edited: a page per new screen |
| tests | each | see "Proof, part 2" |
| `docs/design/DESIGN.md` | each, when built | §8 names the new components; §15 row 14 marked built; §11's lines are already set (part 1 question 3) |
| `docs/system-review/05-chat-info-groups-and-contacts.md`, `03-conversation-and-messaging.md`, `02-chat-list-and-organization.md` | each, when built | the screens, the popup, the menu item |
| `CLAUDE.md` | each, when built | the test and image counts |

#### The shell (`shell/MainShell.kt`)

- **Keys** (all `fromTheSide`; each `toString` hides names): `GroupInfoKey(chat: ChatId, opening: Int)`,
  `EditGroupKey(chat: ChatId, focus: EditFocus)` with `enum EditFocus { None, Description }`,
  `GroupPermsKey(chat: ChatId)`, `InviteLinkKey(chat: ChatId)`, `JoinRequestsKey(chat: ChatId)`,
  `AddMembersKey(chat: ChatId)`, `NewGroupKey(opening: Int)`. DESIGN §10's `NewGroupKey(step)` becomes one key whose
  steps are pages inside it (part 2 question 4).
- **`openGroupInfo(chat)`** pushes `GroupInfoKey(chat, ++openings)` when the top is that chat's `ConversationKey`.
  **`openEditGroup`, `openGroupPerms`, `openInviteLink`, `openJoinRequests`, `openAddMembers`** push their key when the
  top is that chat's `GroupInfoKey`. **`openNewGroup()`** pushes `NewGroupKey` when the top is `ChatsKey` or item 21's
  `NewChatKey` (replacing `NewChatKey`, so back from New group returns to Chats).
- **Item 21's opens** gain the group keys: `openContactInfo(person)` also pushes over a `GroupInfoKey` (its `chat` is
  the group, so Message there opens the person's chat); `openMedia(chat)` and `openPhoto(id, name)` also push over a
  `GroupInfoKey` for that chat, and `PhotoKey` gains `clover: Boolean = false` (the group's photo is drawn clipped to
  Clover, spec "Group info"); `openViewer` also opens over a `ChatMediaKey` reached from group info (item 21's rule
  covers it, since the key's chat is the request's).
- **`open(chat)`** (item 18's `open(chat, at)`) also pops the seven new keys before it pushes, as item 21's do. So
  Message on a member opens that chat in place of the group's, and New group's Made opens the new group over Chats.
- **Search and Starred** from group info: Search pops to the group's conversation (`back()`) and sets item 21's
  `pendingSearch`; Starred calls item 18's `openStarred(chat)` after the same pop.
- **`pendingRefused: StateFlow<PendingRefused?>`** with `PendingRefused(chat: ChatId, name: String, refused:
  List<Refused>, mayShareLink: Boolean)` and `takeRefused()`: set by New group's "made, some people not added" (which
  then opens the group) and by Add members' refusals (which then pops back to group info). The shell draws
  `refusedOverlay(pending)` (the slot below) while the top is that chat's `ConversationKey` or `GroupInfoKey`, so the
  dialog shows where the spec puts it, and calls `takeRefused()` when it closes (part 2 question 7). Rotation keeps
  `pendingRefused` (the shell view model's `SavedStateHandle`, ids and reasons only).
- **The overlay's view models:** `refusedOverlay` runs inside `ScopedViewModels(key)` (`shell/ScopedViewModels.kt`):
  a `ViewModelStoreOwner` that also implements `HasDefaultViewModelProviderFactory` by handing on the activity's Hilt
  factory and creation extras, provided through `LocalViewModelStoreOwner`, with `store.clear()` on dispose. So the
  invite sheet's view model, and the link it holds, end when the overlay closes. After a rotation the link is asked
  for again.
- **Notices:** New group's follow-up words ("The group was made, but these settings didn't change: …") go through item
  21's `notice`, which the conversation's snackbar host shows once.
- **Leaving a screen when the group changes:** each group screen's view model closes it with `onBack()` when the
  rule under "Rules for every group screen" says so; the shell needs nothing more.
- **Slots** (each with its route as the default, as item 18's and 21's slots do): `groupInfo: @Composable
  (GroupInfoKey, GroupExits) -> Unit`, `editGroup`, `groupPerms`, `inviteLink`, `joinRequests`, `addMembers`,
  `newGroup: @Composable (NewGroupKey, NewGroupExits) -> Unit`, `refusedOverlay: @Composable (PendingRefused, () ->
  Unit) -> Unit`. `GroupExits(onBack, onEdit: (EditFocus) -> Unit, onPerms, onInviteLink, onRequests, onAddMembers,
  onMedia, onStarred, onSearch, onPhoto, onOpenChat: (ChatId) -> Unit, onContactInfo: (String) -> Unit, onViewer,
  onLeftAndDeleted)`; `onLeftAndDeleted` returns to Chats with `select(ChatsKey)`. `AddMembersExits(onBack,
  onRefused: (PendingRefused) -> Unit)`. `NewGroupExits(onBack, onMade:
  (ChatId, PendingRefused?, String?) -> Unit)` (the string is the follow-up notice). `ConversationExits` gains
  `onOpenGroupInfo: (ChatId) -> Unit`.
- **The nav bar** is hidden on every new key, as item 21's rule already says (it shows only for a `TopLevelKey`).
- **Class doc:** the stack rule gains: over a group's conversation, group info, over which Edit group, Group
  permissions, Invite via link, Pending requests, Add members, contact info, the media screen or the photo view may sit;
  New group over Chats.
- **Tests:** `MainShellTest` gains each open's allowed and refused tops, `open(chat)` popping the new keys, Message on a
  member, New group from Chats and from New chat, `pendingRefused` shown over its chat only and taken once, and
  `onLeftAndDeleted`.

#### Rules for every group screen

- **Live:** each view model reads `GroupRepository.group(chat)` and recomposes on every change (AC-20).
- **The owner removed:** when the summary turns `left = true` while a screen other than group info is open, that screen
  shows "You're no longer a member of this group." once and calls `onBack()`; group info becomes the left group's.
- **A role drop:** when `mayManage`, `mayEditInfo` or `mayAdd` turns false while a dialog, sheet or screen that needs it
  is open, it closes with "You're no longer an admin of this group." (one snackbar, on group info's host), and Edit
  group, Group permissions, Pending requests and Add members call `onBack()`. Invite via link closes only when
  `mayShareLink` turns false.
- **The chat gone** (`group(chat)` emits `null`): every group screen calls `onBack()` until group info is gone too.
- **Failure words:** one `fun failureText(failure: GroupFailure, adding: Boolean): Int` in `info/group/` maps part 1's
  `GroupFailure` to the spec's member sheet words; every screen uses it.
- **Names in words:** `firstName(name)` cuts at 20 characters with "…", `groupName(name)` at 40, counted in code
  points; both in `info/group/Names.kt`, with a test.
- **Snackbars:** one `SnackbarHost` per screen fed by a `SharedFlow<GroupNotice>` of string ids and arguments, as the
  conversation's; failures play `ZapHaptic.Reject`, done actions `Confirm`.
- **Unlink (AC-26):** every new key sits inside `MainShell`, which `OnboardingHost` removes on unlink; `UnlinkTest`
  opens each screen on the fake and unlinks.
- **Logs:** the screens log nothing; the view models' `toString`s and the UI states' hide names, numbers, the link and
  the description.

#### The header tap (`conv/TopBar.kt`)

- Item 21 made `TitleRow` one `clickable` in a direct chat. In a group (`ChatKind.Group`, left or not) the same
  `clickable` is spoken "Group info" and calls `onOpenGroupInfo(chatId)`. Broadcast lists and the "You" chat stay not
  tappable. The avatar keeps `sharedAvatar("avatar-$chatId")`, so it moves to group info's hero on the shared X axis;
  under reduced motion only the fade (spec "Opening group info").
- `ConversationRoute` passes `exits.onOpenGroupInfo`. `TopBarTest` gains: a group's header opens group info, a left
  group's too, a broadcast list's does nothing.

#### Group info (`info/group/`, PR info)

**`GroupInfoViewModel`** (`@HiltViewModel` with assisted `chat`, as `ConversationViewModel`) over `GroupRepository`,
`GroupMembers`, `JoinRequestRepository`, `ContactRepository` (`saved`), `ConversationRepository` (`ownIds`, the names),
`SharedRepository`, `ChatActionRepository`, `ChatStarter`, `LocaleProvider` and `ZoneProvider`, on `Dispatchers.Default`
for the member work:

- **State** (`GroupInfoUiState`): `name`, `memberCount: Int`, `left: Boolean`, `photo: Boolean`, `description:
  String?`, `descriptionExpanded`, `created: CreatedLine?` (`ByYou(date)`, `ByName(name, date)`, `DateOnly(date)`; null
  when the date is not known), `mayEdit`, `mayAdd`, `mayShareLink`, `mayManage`, `onlyAdminsEdit: Boolean` (the
  "Only admins can edit this group's info" line), `media: MediaRowUi`, `carousel`, `mute: MuteUi` (item 21's types),
  `requests: Int?` (null: leave the row out), `members: List<MemberRowUi>`, `search: String?` (null while the field is
  closed), `sheet: MemberSheetUi?`, `dialog: GroupDialog?`, `busy: Set<GroupBusy>`. `MemberRowUi(id, name, second:
  String?, admin, own)`. `GroupDialog { Exit; ExitDelete; Delete; Remove(member); Mute; Unmute }`. `GroupBusy {
  Leaving; Member(id) }`.
- **Members:** `GroupMembers.ordered(summary, ownIds, saved, locale, names)`, recomputed with `mapLatest` when the
  summary, `saved` or `ownIds` changes; `second` is the member's number when not saved; the header counts
  `memberCount`. **Search:** `GroupMembers.search(members, query)` with `mapLatest`; the field shows when `memberCount
  > 10`; the Add and Invite rows hide while `search` is not blank. `search` lives in the `SavedStateHandle`.
- **Requests:** `JoinRequestRepository.requests(chat)` collected only while `mayManage && !left`; `requests` is its
  size, null on `null` or 0 (spec: row only with at least one).
- **Created:** `GroupDetails.createdAtMs` in the phone's medium date format (`DateTimeFormatter.ofLocalizedDate(MEDIUM)`
  in the zone); `creator` equal to an own id gives `ByYou`.
- **Media, Notifications:** as item 21's contact info, for the group's chat: `SharedRepository.lists(chat)`, the mute
  values and dialogs, `ChatActionRepository.mute`.
- **The member sheet:** `openSheet(id)` for any row but the owner's; `MemberSheetUi(member, showAdminRows =
  mayManage && !member.creator && !left, showRemove = mayManage && !left)`. `message(id)`: `ChatStarter.open(ChatId(id),
  name)`, `Open` calls `onOpenChat`. `view(id)`: `onContactInfo(id)`. `promote(id)` and `dismiss(id)`:
  `changeMember(chat, id, Promote / Demote)`; `Done` closes the sheet with "{first name} is now an admin" / "… is no
  longer an admin"; `Failed` keeps it with `failureText`. `remove(id)` opens `Remove(member)`; its Remove calls
  `changeMember(…, Remove)`, `Done` closes both with "{first name} removed".
- **Leaving:** `Exit` calls `leave(chat)`: `Done` leaves the screen as the left group's (the summary turns `left`);
  `Failed(NotConnected)` "Connect to WhatsApp to leave this group."; other "Couldn't leave the group. Try again."
  `ExitDelete` calls `leaveAndDelete(chat)`: `Deleted` calls `onLeftAndDeleted()`; `LeftNotDeleted(f)` shows item 17's
  delete failure words for `f` and stays on the left group; `NotLeft(f)` as Exit's failures. `Delete` (a left group)
  is item 21's moved `DeleteChatDialog` and `ChatActionRepository.delete`, done when the chat leaves the list. Each
  runs in `viewModelScope`, so rotation does not cancel it.
- **Live:** a removed owner turns the screen into the left group's in place; open dialogs and the sheet close when the
  role drop rule says so.

**`GroupInfoScreen`** (`LazyColumn`, `contentPadding` for the bars, keyed by row):

- **Top bar:** a plain 64 dp `TopAppBar` with back and no title, as item 21's contact info; actions:
  `ZapIconButton(edit)` spoken "Edit group" when `mayEdit && !left`; `MoreVert` spoken "More options" opening `ZapMenu`
  with "Group permissions" when `mayManage && !left` (not drawn otherwise).
- **Hero:** `ShapeAvatar(chat, name, 132.dp, hero = true, heroShape = HeroShape.Clover4, modifier =
  Modifier.sharedAvatar("avatar-$chat"))`; with no photo the group icon (`group`) on `tertiaryContainer`, never
  initials (`ShapeAvatar` gains `groupIcon: Boolean`, drawn in place of initials when there is no photo). Tappable,
  spoken "View photo", only while `LocalAvatars.current.small(chat) != null`; a tap calls `onPhoto`.
  `AvatarRequests(setOf(chat))`.
- **Name** `headlineMedium`, two lines then "…"; under it `bodyMedium` "Group · 5 members" (plurals
  `group_count`), or "Group · You're no longer a member".
- **Description card** (`surfaceContainerHigh`, radius 24): `markupText` of the description with links tappable and no
  mentions, `maxLines = 3` unless expanded, with "more" when it overflows; then the created line in `bodySmall
  onSurfaceVariant`. With no description: "Add group description" as `ZapButton(style = Text)` (calls
  `onEdit(Description)`) when `mayEdit && !left`, else only the created line; the card is left out when both are
  empty. Under it, "Only admins can edit this group's info" when `onlyAdminsEdit`.
- **Actions:** item 21's `ZapActionGroup` with Add (`person_add`, when `mayAdd && !left`, calls `onAddMembers`) and
  Search (`search`, calls `onSearch`).
- **Rows:** item 21's media row and carousel; Starred messages (`star`); Notifications (`notifications`, the mute text,
  not when left); Pending requests (`how_to_reg`, the count at its end, when `requests != null`, calls `onRequests`).
  Each is a `ZapSegmentedAction`.
- **Members:** a header "5 members" (`labelLarge`, `heading()`) with a 48 dp search `ZapIconButton` (spoken "Search
  members") when `memberCount > 10`; the button turns the header into item 18's `ZapSearchField(container = true)`,
  placeholder "Search members", clear spoken "Clear search", with a back button spoken "Close search"; back closes it
  first. Then `ZapSegmentedAction`s: Add members and Invite via link (40 dp `primary` icon circles) when allowed, not
  left and not searching; one per member: 40 dp `ShapeAvatar`, the name, the number line when `second`, an "Admin"
  chip (`secondaryContainer`, `labelSmall`) at its end; spoken "{name}, admin" for an admin. The owner's row reads
  "You" and takes no tap. "No members match “{query}”" when a search finds none. `AvatarRequests(listState) { it.key
  … }` covers the rows (keys are `member-$id`).
- **Danger:** `ZapSegmentedAction`s in `error`: Exit group (`logout`) and Exit and delete (`delete`) while a member;
  Delete group (`delete`) when left. While `Leaving`, the pressed row shows a 24 dp `ZapLoadingIndicator` and both
  rows are disabled.
- **The member sheet** (`MemberSheet.kt`, `ZapSheet`): 56 dp avatar, name (`titleMedium`) and number or "~profile
  name" (`bodyMedium`); rows Message {first name} (`chat`), View {first name} (`person`), Make group admin
  (`add_moderator`) or Dismiss as admin (`remove_moderator`), Remove {first name} (`person_remove`, `error`). A row
  busy shows a 24 dp loader at its end; the others are disabled meanwhile.
- **Dialogs** (`LeaveDialogs.kt`; M3 `AlertDialog` with `ZapButton(style = Text)` buttons, the confirming one in
  `error`, as item 17's): "Exit {group}?" / "Only group admins will be notified that you left the group." / Cancel,
  Exit; "Exit and delete {group}?" / "You'll leave the group and its messages will be deleted on this device and on your
  phone." / Cancel, Exit and delete; "Remove {first name} from {group}?" / Cancel, Remove. Delete group, Mute and
  Unmute are item 21's moved dialogs. Every dialog and the sheet live in the UI state, so rotation keeps them.

#### Mentions in the composer (`conv/mention/`, PR info)

- **The span list:** `ComposerUi` gains `mentions: List<MentionSpan>` beside its `TextFieldValue` (Compose's
  `TextFieldValue` annotations do not survive `ComposerController.cap()`, 417-427, so spans are kept apart) and
  `popup: MentionPopupUi?` with `MentionPopupUi(rows: List<Mentionable>, query: MentionQuery)`.
- **`MentionEditing`** (pure functions, `conv/mention/MentionEditing.kt`):
  - `fun reconcile(old: TextFieldValue, new: TextFieldValue, spans: List<MentionSpan>): Pair<TextFieldValue,
    List<MentionSpan>>`. It finds the one changed range between `old.text` and `new.text` (common prefix and suffix).
    Spans wholly before it stay; spans wholly after it shift by the length change; a span the change touches is
    dropped and its text stays plain (spec "typing inside it turns it back into plain text"), except **one character
    removed at a span's end with the cursor there**, which removes the whole span's text and puts the cursor at its
    start (spec "backspace at its end removes the whole"). Text inserted adds no span, so paste holds no mentions.
  - `fun query(value: TextFieldValue, spans: List<MentionSpan>): MentionQuery?` with `MentionQuery(start: Int, typed:
    String)`: the collapsed cursor's "@" word: an "@" at index 0 or after a space or new line, not inside a span, with
    the cursor after it and at most 40 characters between; `typed` may hold spaces (the popup stays while `typed` still
    matches, "@Ada L").
  - `fun pick(value, spans, query, pick: Mentionable): Pair<TextFieldValue, List<MentionSpan>>`: replaces "@" and
    `typed` with "@{name} " (Everyone: "@all "), adds a span over "@{name}" (without the space) with the member's id
    (Everyone: part 1's everyone id), and puts the cursor after the space.
  - `fun cut(spans, length): List<MentionSpan>`: keeps spans that end within `length`, for `cap()`.
- **`ComposerController`:** `onValueChange` runs `reconcile` before `cap()` and `cut` after it; then `query`, and when
  the chat is a group the owner may send in and a query exists, `GroupMembers.mentionable(members, typed, everyone =
  mayMentionEveryone)` off the main thread (`withContext(Dispatchers.Default)`, the latest query wins with
  `mapLatest`); an empty result closes the popup (spec). `pickMention(index)` applies `pick` and closes the popup.
  `closePopup()` is system back while the popup is open (`BackHandler(popup != null)` in the screen), so back does
  not leave the conversation.
- **Send and edit:** `send` calls `MentionText.encode(text, spans)` and passes `encoded.text` and `encoded.ids` to
  part 1's `send(…, mentions)`; Edit mode (item 11) fills the field from `MentionText.decode(message.text,
  message.mentions, names)` and sends through `edit(…, mentions)` the same way. A quoted reply adds no span.
- **Drafts** keep the shown text only: a draft brought back has no spans, so its "@Ada" is plain text (part 2 question
  5). Rotation keeps the spans (`SavedStateHandle`, ids and offsets only).
- **The members:** `ConversationViewModel` collects `GroupRepository.group(chat)` and `GroupMembers.ordered` for a
  group and hands the list to the controller; in a 1:1 chat the controller never opens the popup.
- **The look:** `MentionHighlight(spans, color)` is a `VisualTransformation` with `OffsetMapping.Identity` that adds
  `SpanStyle(color = colorScheme.primary, fontWeight = W600)` over each span; `ConversationComposer` passes it to
  `ComposerPill`. The popup is drawn through `ComposerPill`'s new `popup` slot, above the reply card, so it sits over
  the list and directly above the composer (ConversationScreen 371-413).
- **TalkBack:** the popup's container is a polite live region announcing "{n} suggestions"; rows read "{name},
  mention"; the first row comes first in reading order.

#### Edit group and the photo (`info/group/edit/`, PR admin)

- **`GroupPhotos`** (`data/groups/GroupPhotos.kt`, `@Inject constructor(maker: GroupPhotoMaker, groups:
  GroupRepository)`): `suspend fun set(chat, source: String, edit: PhotoEdit): GroupOutcome` (`maker.make`, then
  `groups.setPhoto(chat, jpeg)`; an unreadable photo gives `Failed(Failed)` and sends nothing); `suspend fun
  remove(chat)
  = groups.setPhoto(chat, null)`; `suspend fun bytes(source, edit): ByteArray?` for New group. Feature modules cannot
  reach `:core:media` (TRD §6.2), so this is the one way in. `FakeGroupPhotos` records each call.
- **`EditGroupViewModel`** (assisted `chat`, `focus`): state `name: TextFieldValue`, `description: TextFieldValue`,
  `touched: Set<Field>`, `saving`, `nameError: Int?`, `descriptionError: Int?`, `photo: PhotoUi` (`None`, `Shown`,
  `Sending`), `sheet`, `crop: CropRequest?` (the picked source while the crop editor is open), `discard: Boolean`.
  - **Fields** start from the summary; a later summary updates a field not in `touched` (spec "Changes made
    elsewhere"); typing adds it to `touched`. Input past `GroupLimits` is not taken (the change is dropped, counted with
    `GroupLimits.length`).
  - **Save** is enabled when the name is not blank and at least one field differs from the summary. It sends `rename`
    and then `describe`, only for what changed; both `Done` returns with `onBack()`; a failed part keeps the screen with
    its words ("Couldn't change the name. Try again." / "… the description. …"), `Refused` with "Only admins can edit
    this group's info.". Not connected: "Connect to WhatsApp to edit this group." and nothing sent.
  - **The photo:** the sheet's Take photo and Choose from gallery start item 13's camera and picker; a picked source
    opens item 13's crop editor with the square lock; Done calls `GroupPhotos.set` at once (`Sending`, the hero's
    loader); Remove photo opens "Remove group photo?", then `remove`. Failures as the spec's words. Discard does not
    undo a photo already sent.
  - **Back** with a field changed opens "Discard changes?" (Keep editing, Discard).
- **`EditGroupScreen`:** `ZapSubScreenBar("Edit group")` with a Save `ZapButton(style = Text)` (a 20 dp loader while
  saving); the Clover 140 hero with a `photo_camera` badge, spoken "Change group photo"; `ZapCountedField` "Group name"
  with an emoji `ZapIconButton` that opens item 19's emoji panel when built (an IME switch until then) and the counter
  "14 / 100"; `ZapCountedField` "Description", multi-line, counter only within 100 of 2,048. `focus = Description`
  requests focus there. `PhotoSheet` is a `ZapSheet` with the three rows.

#### Running the group (`info/group/`, PR admin)

- **Add members** (`AddMembersViewModel`, assisted `chat`, over `ContactRepository`, `NumberCheckFactory`,
  `GroupRepository`): the picker (below) with the group's members as `locked` (ticked, greyed, "Already in the group");
  `ZapLargeFab(check)` spoken "Add members" once one is picked, a loader while waiting. `add(chat, picked)`: `Added(all,
  [])` closes with "Ada added" / "3 people added" (through item 21's `notice`, shown on group info); with `refused` it
  calls `onRefused(PendingRefused(…))`, and the shell pops to group info and shows `RefusedDialog` there (with "Ada
  added" first when some were added); `Failed` keeps the picker with `failureText(…, adding = true)`.
- **`RefusedDialog`:** an `AlertDialog` "Couldn't add everyone" with one section per `AddRefusal` that has people, in
  the spec's order and words, each listing names; under the privacy section "Invite via link" (`ZapButton(Text)`) when
  `mayShareLink`; "OK" closes it.
- **The invite sheet** (`InviteViewModel` over `GroupRepository.inviteLink`, `InviteSender`): opened from the dialog's
  Invite via link; `ZapSheet` titled "Invite via link" with each `invitable(refused, known)` person ticked (`PickRow`),
  the preview "Join my WhatsApp group {group}: {link}" (a loader until the link arrives, the invite link screen's
  failure words when it fails), and Send (`ZapButton(Filled)`, spoken "Send invite link"), enabled once the link is in
  and one is ticked. Send calls `InviteSender.send(text, ticked)` and closes with "Invite sent to Ada" / "Invite sent to
  3 people" (the count `send` returns). The link and text live only in this view model, cleared in `onCleared`.
- **Group permissions** (`GroupPermissionsViewModel`): `PermissionRows` draws "Members can" with four `ZapSwitchRow`s
  (Edit group settings, Send messages, Add other members, Invite via link, with the spec's supporting lines) and
  "Admins" with Approve new members; then an "Invite link" `ZapSegmentedAction` (`link`, `chevron_right`). A change
  moves the switch and shows its loader; `setPermission` `Done` keeps it, `Failed` moves it back with the failure words.
  Turning approval off while `JoinRequestRepository.requests` holds at least one opens "Turn off approval?" ("Everyone
  waiting will be added to the group.", Cancel, Turn off) first. The switches read `GroupDetails` (`!infoLocked`,
  `!announce`, `membersAdd`, `membersShareLink`, `approval`); while `settingsKnown` is false they are disabled. Each
  switch plays `ToggleOn` / `ToggleOff`.
- **Invite via link** (`InviteLinkViewModel`): asks `inviteLink(chat, reset = false)` in `init`; state `link:
  InviteLink?`, `loading`, `failure: Int?`. Copy link: `copySensitive`, "Link copied" only when it returns true (below
  API 33). Share link: `Intent.ACTION_SEND` with `EXTRA_TEXT` "Join my WhatsApp group {group}: {link}" through
  `Intent.createChooser`. Reset link (when `mayManage`): "Reset this link?" dialog, then `inviteLink(chat, reset =
  true)`,
  "Link reset". Failures: "Couldn't get the link." with Try again; not connected "Connect to WhatsApp to see this
  group's
  link."; `Refused` "Only admins can see this link." then `onBack()` after the snackbar. The screen:
  `ZapSubScreenBar("Invite via link")`, the 72 dp avatar and name, the link in `bodyLarge primary`, the warning text,
  Copy and Share as `ZapButton(Tonal)` with icons, Reset as `ZapButton(Text)` in `error`. The link lives only in this
  view
  model, cleared in `onCleared`; it never enters a `SavedStateHandle`, so rotation keeps it only through the view model.
- **Pending requests** (`JoinRequestsViewModel` over `JoinRequestRepository`): rows newest first (the repository's
  order), each the 48 dp avatar, the name (the number when not saved) and the time ("2 hours ago", "Yesterday",
  through `DateUtils.getRelativeTimeSpanString`, the conversation's existing relative words where they exist);
  Reject (`ZapButton(Text)`) and Approve (`ZapButton(Tonal)`); a busy row shows its loader. `Done` approve: "{first
  name} added"; reject: "Request rejected"; `AlreadyAnswered`: "This request was already answered"; `Failed`:
  `failureText`. A row another admin answered leaves with the next read, with no snackbar. An empty list (all
  answered) calls `onBack()`; `null` (not connected) shows "Connect to WhatsApp to see requests." in place of the list.

#### The picker (`info/picker/`, PR admin)

`MemberPicker(state: PickerUi, onToggle, onQuery, onRemoveChip, …)`, stateless, used by Add members and New group's
step one; `PickerState` (plain class held by each view model) builds `PickerUi(chips, sections, letters, query,
results, numberRow, locked: Set<String>)` from item 21's `ContactRepository.saved`, `sections`, `contactResults` and
the number check:

- **Top:** `ZapChipRow` of the picked people (avatar, first name, `close` spoken "Remove {name}"), newest at the end,
  scrolling sideways and to the newest on each pick; then `ZapSearchField(container = true)` "Search name or number".
- **List:** item 21's sections with letter headers and `ZapFastScroller`, each row a `PickRow` with its checkbox; the
  owner is not listed; a locked row is ticked, disabled, with "Already in the group". A tap toggles and plays
  `ZapHaptic.SegmentTick` (DESIGN §8).
- **A typed number:** item 21's `readNumber` and the number check give the first row "Add +91 98765 43210" with item
  21's check words; once on WhatsApp it is picked by the number WhatsApp returns.
- **Rotation:** the picked ids and the query in the `SavedStateHandle` (AC-21).
- **1,024 contacts:** the list is lazy and keyed by id; the chips row is lazy too.

#### New group (`info/newgroup/`, PR new)

- **Opened from** item 21's `ZapFabMenu` (New group, `group_add`, second after New chat) and New chat's top rows (a
  New group row, `group_add`, above New contact); both call the shell's `openNewGroup()`. New group lives in
  `:feature:chatinfo` beside Add members because both draw the picker, and feature modules cannot share code (part 2
  question 4).
- **`NewGroupViewModel`** (`@HiltViewModel`) over `ContactRepository`, `NumberCheckFactory`, `NewGroupRepository`,
  `GroupPhotos`: state `page: NewGroupPage { Members, Details, Permissions }`, the picker, `name: TextFieldValue`,
  `photo: PickedPhoto?` (source and edit), `timer: Timer { Off, Day, Week, NinetyDays }`, `permissions:
  NewGroupPermissions` (part 1's defaults), `creating`, `error: Int?`, `noAnswer: Boolean`, `discard`. All but the photo
  bytes in the `SavedStateHandle`.
- **Pages:** inside one key, an `AnimatedContent` with item 21's `fromTheSide` spec (fade only under reduced motion);
  back from Details goes to Members, from Permissions to Details, from Members leaves (with the discard rule). The top
  bar's subtitle on Members: "Add members" or "3 of 214 selected" (plurals).
- **Members:** the picker; `ZapLargeFab(arrow_forward)` spoken "Next" once one is picked.
- **Details** (DESIGN NewGroupDetails): Cookie9 140 `ZapHero` with `add_a_photo` and "Add group photo" (the picked
  photo once picked), which opens `PhotoSheet` (Remove photo only once picked; it only unpicks); `ZapCountedField`
  "Group name" (required, emoji button, "0 / 100"); `ZapSegmentedAction`s Disappearing messages (the chosen time) and
  Group permissions (`chevron_right`, opens the Permissions page); "Members · 3" with the picked avatars in a row; and
  `ZapButton(Filled, Large)` "Create group" at the bottom with `imePadding()`, enabled when the name is not blank,
  showing a loader while creating.
- **Disappearing messages:** item 21's moved `MuteDialog` layout (radio rows), as `TimerDialog` in
  `info/newgroup/`, choices Off, 24 hours, 7 days, 90 days;
  `expirationS` 0, 86,400, 604,800 and 7,776,000. Item 23 reuses these choices.
- **Permissions page:** the same `PermissionRows` over local state; nothing is sent; no "Invite link" row.
- **Create:** `GroupPhotos.bytes(photo)` then `NewGroupRepository.create(NewGroup(…))`; a second tap while `creating`
  does nothing (and part 1's `InFlight` sends once anyway).
  - `Made(chat, [], [])`: `onMade(chat, null, null)`.
  - `Made(chat, unadded, notSet)`: `onMade(chat, pending, notice)`, where `pending` lists `unadded` as privacy refusals
    (part 1 question 1) and `notice` is "The group was made, but these settings didn't change: {list}. Change them in
    group info." with `notSet` named "Edit group settings", "Send messages", "Group photo", joined by the locale's list
    words; null when `notSet` is empty.
  - `NotMade(failure)`: the spec's five words under the button.
  - `NoAnswer`: "WhatsApp didn't answer. Check your chats before trying again. The group may have been made."; the view
    model collects `NewGroupRepository.late` while alive, and a `Made` for this screen's request goes on as Made.
- **Discard:** leaving Details or Members with a name typed or a photo picked opens "Discard this group?" (Keep
  editing, Discard).

#### New components, part 2

Each in `core:designsystem` with a test and screenshots (light, dark, right to left, 200 % text), under DESIGN's
tokens; none uses an experimental API outside `ds/` (`expressiveOptInCheck`).

- **`ZapMentionPopup(rows: List<MentionRowUi>, announcement: String, onPick: (Int) -> Unit, modifier)`**, with
  `MentionRowUi(key: String, name: String, avatarId: String?, everyone: Boolean)`: a `surfaceContainerHigh` card,
  radius 20, 8 dp padding, rows 48 dp, radius 16, at most 4 visible then scrolling (`heightIn(max = 4 × 48 dp + 16
  dp)`), the first on `secondaryContainer`; each row a 32 dp `ShapeAvatar` (or `groups` for Everyone) and the name in
  `bodyLarge`, one line with "…". As DESIGN §8's mention popup (DESIGN.md 350).
- **`ZapSwitchRow(title, supporting, checked, busy, enabled, onChange, position: SegmentPosition)`:** a segmented row
  (item 21's `ZapSegmentedAction` shapes) with an M3 `Switch` at its end, its thumb icon `check` when on (DESIGN.md
  246);
  `busy` adds a 20 dp `ZapLoadingIndicator` before the switch; the whole row is `toggleable`, reading its title and
  state.
- **`ZapCountedField(value, onValueChange, label, count: Int, max: Int, showCountFrom: Int = 0, error: String?,
  trailing, singleLine)`:** a filled `TextField` with item 17's `ZapTextFieldDefaults` (DESIGN.md 243) and the counter
  "{count} / {max}" as supporting text from `showCountFrom` on; the error replaces it.
- **`ZapLargeFab(icon, label, onClick, loading: Boolean)`:** M3 `LargeFloatingActionButton`, 72 dp, radius 24 per
  DESIGN's FAB 72; a loader in place of the icon while `loading`.
- **`ZapChipRow(chips: List<ChipUi>, onRemove)`:** a `LazyRow` of `InputChip`s with a 24 dp avatar and a trailing
  `close`; scrolls to the end when a chip is added.
- **`ShapeAvatar`** gains `groupIcon: Boolean = false` (the `group` icon on `tertiaryContainer` in place of initials).

#### Words, part 2

Every text is a string resource; plurals where a count is shown; the right-to-left order comes from the resources.
Group info side (`group_`): "Group info", "Edit group", "More options", "Group permissions", "View photo", "Group ·
{n} members" / "Group · 1 member", "Group · You're no longer a member", "more", "Created by {name}, {date}", "Created by
you, {date}", "Created {date}", "Add group description", "Only admins can edit this group's info", "Add", "Search",
"Pending requests", "{n} members" / "1 member", "Search members", "Close search", "Clear search", "Add members",
"Invite via link", "Admin", "{name}, admin", "You", "No members match “{query}”", "Exit group", "Exit and delete",
"Delete group", the member sheet's rows and every dialog, snackbar and failure word quoted in spec "The member sheet",
"Leaving", "Editing", "Add members", "Group permissions", "The invite link", "Inviting people WhatsApp won't add" and
"Join requests", plus "Couldn't add everyone", "OK", "Connect to WhatsApp to see requests.", "You're no longer a member
of this group.", "You're no longer an admin of this group.". New group side (`newgroup_`): "New group", "Add members",
"{n} of {total} selected", "Next", "Add group photo", "Group name", "Disappearing messages", "Off", "24 hours", "7
days", "90 days", "Members · {n}", "Create group", spec "New group"'s outcome words, "Edit group settings", "Send
messages", "Group photo", "Discard this group?", "Keep editing", "Discard". Picker (`picker_`): "Search name or number",
"Remove {name}", "Already in the group", "Add {number}". Chats side: "New group". Conversation side: "Group info",
"Everyone", "{n} suggestions", "{name}, mention".

#### Screenshots, part 2

`captureScreen` with the five variants (`Dark`, `Light`, `Amoled`, `DarkLargeFont`, `DarkRtl`) over `SampleGroups`'s
states (DESIGN §12 names, test images from `src/test/resources`, never a real name, number, photo or link; the link
shown is "https://chat.whatsapp.com/SAMPLE0000"):

| Image | States | Against |
|---|---|---|
| `GroupInfo` | admin with photo, description and created line; member when only admins edit; left group; 11 members with search open and no match | DESIGN GroupInfo, as DESIGN §11 now reads |
| `GroupMemberSheet` | admin on a member, admin on an admin, on the creator, member on anyone | no design: owner reviews |
| `GroupLeaveDialogs` | Exit, Exit and delete, Remove | no design: owner reviews |
| `EditGroup` | filled, near the description limit, a field error, saving, the photo sheet | no design: owner reviews |
| `GroupPerms` | admin, a switch busy, settings not known, the approval dialog | DESIGN GroupPerms |
| `InviteLink` | link shown, loading, failed | no design: owner reviews |
| `InviteSheet`, `RefusedDialog` | three people, link loading; four sections | no design: owner reviews |
| `JoinRequests` | three requests, one busy | no design: owner reviews |
| `AddMembers` | two picked, members locked, number row | no design (New group's step one) |
| `NewGroupMembers`, `NewGroupDetails` | none picked, three picked; empty, filled with photo and timer, a create failure | DESIGN NewGroupMembers, NewGroupDetails |
| `ConvGroup`, `ComposerReply` | the header with the tap target; the popup with 4 rows and Everyone, a mention in the field | DESIGN ConvGroup, ComposerReply |
| Components | `MentionPopup`, `SwitchRow`, `CountedField`, `LargeFab`, `ChipRow`, the group icon avatar | DESIGN §8 |

Each image differing from its design lists the difference in build.md; the screens with no design go to the owner
with the pull request (spec "Screens with no design of their own"). `CLAUDE.md`'s image count grows by the new images.

#### Order of work, part 2

1. **`feature/groups-info`:** the six icons; `ZapMentionPopup`, `ShapeAvatar.groupIcon`, `ComposerPill`'s two
   parameters; the shell's group info key and opens; the header tap; group info, the sheet and leaving; the composer's
   spans, popup, send and edit; screenshots and tests; system reviews 03 and 05.
2. **`feature/groups-admin`** (after item 13's part 2 merges): `copySensitive` moved, `ZapSwitchRow`,
   `ZapCountedField`, `ZapLargeFab`, `ZapChipRow`; `GroupPhotos`; the picker; Edit group and the photo; Add members,
   the refused dialog and the invite sheet; Group permissions; Invite via link; Pending requests; their keys.
3. **`feature/groups-new`:** New group, its key and `pendingRefused`, the menu item and New chat's row; system review
   02; then the hands-on run (AC-28).

Each step: module first (`:core:designsystem`, `:feature:chatinfo`, `:feature:conversation`, `:feature:chats`,
`:app`: compile, detekt, unit tests), then `spotlessCheck detekt lint test verifyRoborazziDebug` once (CLAUDE.md
"Module first, then everything"). No Rust check: part 2 changes nothing in `rust/`, `core/` or `scripts/`. Phone tests
are not needed for part 2's own tests; the hands-on run is on the phone.

#### Risks, part 2

- **The composer's spans drifting from the text:** every edit path (typing, paste, IME composition, `cap()`, Edit mode,
  a picked row, a draft) must pass through `reconcile`. Limited by `MentionEditingTest`'s table of edits and a property
  test that runs 1,000 random edits on a text with three spans and checks that each span still covers "@" plus its name.
- **IME composition** (a Gboard word being composed over a span's end) can report a replace of several characters; the
  rule treats it as a touch, so the span turns plain rather than being kept wrongly.
- **Typing speed in large groups:** `mentionable` over 1,024 members runs per keystroke off the main thread with the
  latest query winning; `MentionPopupSpeedTest` types 20 characters on the 1,024-member sample and checks each popup
  update lands within one frame budget after part 1's 16 ms.
- **Many names on group info:** 1,024 rows in a lazy list with stable keys; `GroupInfoScrollTest` scrolls the sample
  end to end in Robolectric with no recomposition of off-screen rows (a recomposition counter), and the hands-on run
  looks at it on the phone (AC-25).
- **Item 13's crop editor:** its square lock is item 13's to add; if item 13's part 2 lands without it, step 2 adds the
  `square` parameter in item 13's file first, with item 13's tests kept green.
- **Other items' names moving** before this is built: checked first (part 2 question 2).
- **The real account:** every admin action changes a real group; the hands-on run touches only the test group.

#### Proof, part 2

| AC | Checked by |
|---|---|
| AC-1 | `TopBarTest` (group, left group, broadcast); `MainShellTest` (`openGroupInfo` over its conversation only) |
| AC-2 | `GroupInfoViewModelTest` on the fakes: rows per role (admin, members-edit member, admins-only member, creator, left), with and without photo, description and created date; `GroupInfoScreenTest`: each row present or absent; screenshots `GroupInfo` |
| AC-3 | `GroupInfoViewModelTest`: counts, order You, admins, rest, chips, second lines, privacy id only, one row per member, search by name, accents and digits, Add and Invite rows hidden while searching, the no-match words; the search button only above 10 |
| AC-4 | `MemberSheetTest`: rows per member kind as admin and as member; the owner's row opens nothing; no admin rows on the creator |
| AC-5 | `GroupInfoViewModelTest` on `FakeGroupRepository`: promote, dismiss, remove with its dialog, each `GroupFailure`'s words, two taps sending once, the role drop closing the sheet with its words |
| AC-6 | `GroupInfoViewModelTest`: Exit, Exit and delete with each `LeaveDelete`, Delete group, not connected; `MainShellTest`: `onLeftAndDeleted` returns to Chats; screenshots `GroupLeaveDialogs` |
| AC-7 | `EditGroupViewModelTest`: blank name, 100 and 101 code points, emoji and right-to-left names, 2,048, removing the description, one of two failing, refused, not connected, discard, the touched-field rule on a live change; screenshots `EditGroup` |
| AC-8 (screen half) | `EditGroupViewModelTest` on `FakeGroupPhotos`: take, choose, crop Done sends at once, remove with its dialog, each failure and refusal; `NewGroupViewModelTest`: a picked photo goes in the create request; Remove only unpicks |
| AC-9 | `AddMembersViewModelTest`: members locked, two picked, all added, each refusal reason, the group full, not connected; `RefusedDialogTest`: sections, Invite via link only with `mayShareLink` |
| AC-10 | `GroupPermissionsViewModelTest`: each switch on and off, done and failed (moves back), the approval dialog with requests waiting and not without, disabled while not known; `MainShellTest`: not offered to a member (the menu item hidden) |
| AC-11 | `InviteLinkViewModelTest`: link, loading, each failure, refused closing, reset with its dialog; `InviteLinkScreenTest`: Copy calls `copySensitive` and "Link copied" only when it returns true, Share's intent text; `SensitiveCopyTest` (moved): the extra set from API 33; `InviteLinkLogTest`: no state, `toString` or log line holds the link |
| AC-12 | `InviteViewModelTest` on `FakeInviteSender`: untick one, Send sends to the ticked only, nothing before Send, Send off until the link, the count from `send`, a privacy id without a chat left out |
| AC-13 (screen half) | `JoinRequestsViewModelTest`: 0, 1, 3, approve, reject, already answered, another admin answering, a change while open, not connected; group info's row and count |
| AC-14 | `PickerStateTest` and `NewGroupViewModelTest`: pick, unpick, chips, search, a typed number on and not on WhatsApp, back and forth between pages keeping picks; screenshots `NewGroupMembers` |
| AC-15 | `NewGroupViewModelTest`: no name, 100 code points, photo picked and unpicked, timer, permissions, discard; screenshots `NewGroupDetails` |
| AC-16 (screen half) | `NewGroupViewModelTest` on `FakeNewGroupRepository`: Made, Made with `notSet` (the notice words), Made with `unadded` (the pending dialog), each `CreateFailure`'s words, `NoAnswer` then a late `Made` while open, two taps; `MainShellTest`: `pendingRefused` over the new chat |
| AC-17 | `ChatsFabTest` (item 21's) gains New group second; `NewChatScreenTest` gains the row above New contact; screenshots `ChatsFab`, `NewChat` updated |
| AC-18 | `MentionEditingTest`: "@" at the start, after a space and a new line, inside a word (no popup), letters, accents, digits, "@Ada L", Everyone by prefix, pick, backspace at the end, typing inside, paste, `cut`, the property test; `ComposerControllerTest`: Everyone in groups of 32 and 33 as admin and not, back closes only the popup, no popup in a 1:1; `MentionPopupTest`: TalkBack's announcement and row labels; screenshots `ComposerReply` |
| AC-19 (screen half) | `ComposerControllerTest`: send with two mentions and "@all" passes `encoded.text` and ids; Edit mode decodes and a removed span is not sent |
| AC-20 | each view model's test: a rename, photo, description, member joining, leaving, promoted, a permission change and the owner removed while open, with the screens' rules |
| AC-21 | `StateRestorationTester` on each new screen: picks, typed name and description, timer, permissions, member search, scroll, open dialog and sheet, the spans; spoken labels with `onNodeWithContentDescription`; TalkBack on the phone in the hands-on run |
| AC-24 (screen half) | `GroupLogTest` gains the view models' and UI states' `toString`s |
| AC-25 (screen half) | `GroupInfoScrollTest`, `MentionPopupSpeedTest`; a look on the phone in the hands-on run |
| AC-26 | `UnlinkTest` with each new key open |
| AC-27 | the screenshots above; build.md lists each difference |
| AC-28 | the hands-on run below |

**Hands-on (AC-28, intent question 13):** the owner is told before the run and names the test contact for it. On the
phone, a test group made with only that contact (its name and number stay out of the repository): made with a photo,
a timer and the five permissions (Invite via link on, Send messages off); then the name, description and photo edited;
each permission switched; the contact made admin, dismissed, removed and added back; the invite link copied, shared to
only to a chat the owner names for the run, and reset; mentions of the contact and "@all" sent and one edited; group
info, member search
and the popup typed in the debug app's sample host on the 1,024-member sample (made-up data, no account); the approval
dialog only if the
owner names a second number to ask to join (part 1 question 2, else listed as not checked); then Exit and delete, which
ends the test group. Also checked first in this run, before `feature/groups-new` merges: the create request's three
settings and the "Invite via link" switch (part 1's EGM choice); if WhatsApp refuses either, the run stops and the owner
is asked. Each step is checked on the primary phone. The run's notes go in `docs/runs/` without names, numbers or links.

#### Document changes, part 2

- DESIGN §8 names `ZapMentionPopup`, `ZapSwitchRow`, `ZapCountedField`, `ZapLargeFab`, `ZapChipRow` and the group icon
  avatar; §15 row 14 (group info) marked built. §11 already holds the lines part 1 set.
- System reviews 05 (group info and its screens), 03 (the popup and spans), 02 (the menu item and New chat's row), each
  in the pull request that changes the module.
- `CLAUDE.md`'s test and image counts in each pull request.
- Item 13's plan gains nothing from here; if its part 2 has no square lock, step 2 adds it (Risks).

#### Rejected alternatives, part 2

- **New group in `:feature:chats`** (part 1's outline): the picker would be copied into two modules, since Add members
  must be in `:feature:chatinfo` with group info. One module holds both.
- **`NewGroupKey(step)` with one shell key per step:** the picks, name and photo would need a store shared between
  three keys' view models; one key with pages keeps them in one view model.
- **Mentions as `TextFieldValue` annotations:** `cap()` and every `copy()` drop them, and the IME rewrites the
  annotated string; a span list beside the text is checked by one function.
- **Keeping the spans in the draft:** the draft goes to the core as text; spans there would need a core change for a
  small gain (question 5).
- **The invite link in the `SavedStateHandle`:** that writes it to the saved state bundle on disk when the app is
  stopped; the spec holds it in memory only.
- **The refused dialog on the New group screen:** the spec opens the conversation first and shows the dialog there;
  the shell's `pendingRefused` does that without the conversation module knowing about groups' dialogs.
- **A custom crop for groups:** item 13's editor with a square lock, so one editor exists.
- **The refused dialog and invite sheet as shell keys:** a key draws a full screen; the spec asks for a dialog over
  the screen the owner is on, which the overlay gives.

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

### Part 2 questions

1. **Three pull requests.** Part 2 is large. Build it as three branches in order: `feature/groups-info` (group info, the
   member sheet, leaving, the header tap and mentions), `feature/groups-admin` (Edit group, the photo, Add members,
   permissions, the invite link and sheet, requests) and `feature/groups-new` (New group)? Recommendation: yes; the
   first needs only items 17, 18 and 21, the second also waits for item 13's crop editor, and each stays small enough to
   review.
   **Answer (owner, 2026-12-25):** recommendation taken; the owner asked for every open suggestion to be taken and EGM
   reviews kept.
2. **Other items' names.** Items 13, 17, 18 and 21 are not built, and the part 2s of 17, 18 and 21 are drafts.
   Recommendation: this part uses the names their documents give, and is checked again against each as merged before
   building; a moved name is fixed here first.
   **Answer (owner, 2026-12-25):** recommendation taken; the owner asked for every open suggestion to be taken and EGM
   reviews kept.
3. **Item 13's crop editor.** The group photo needs item 13's crop editor locked to a square, and `:feature:chatinfo`
   must be able to reach it. Recommendation: item 13's part 2 puts the editor where every feature module can use it
   (`core:designsystem`) with a square lock; if it lands elsewhere or without the lock, `feature/groups-admin` moves it
   or adds the lock first, keeping item 13's tests green.
   **Answer (owner, 2026-12-25):** recommendation taken; the owner asked for every open suggestion to be taken and EGM
   reviews kept.
4. **Where New group lives.** Add members and New group's step one draw the same picker, and feature modules cannot
   share code. Recommendation: New group goes in `:feature:chatinfo` beside Add members, as one shell key whose steps
   are pages inside it; the menu item and New chat's row only call the shell. This replaces part 1's outline, which put
   New group in `:feature:chats`.
   **Answer (owner, 2026-12-25):** recommendation taken; the owner asked for every open suggestion to be taken and EGM
   reviews kept.
5. **Mentions in drafts.** Drafts go to the core as plain text. Recommendation: a draft keeps the text only, so a
   mention in a draft comes back as plain "@Ada"; rotation keeps mentions. Keeping them would need a core change for
   little gain.
   **Answer (owner, 2026-12-25):** recommendation taken; the owner asked for every open suggestion to be taken and EGM
   reviews kept.
6. **Sensitive copy.** Copy link must mark the clip sensitive, as onboarding's link code does, but that code is in
   `:feature:onboarding`. Recommendation: move it to the design system (`copySensitive`) with its test, and have
   onboarding call it; its look and words do not change.
   **Answer (owner, 2026-12-25):** recommendation taken; the owner asked for every open suggestion to be taken and EGM
   reviews kept.
7. **The "couldn't add" dialog.** The spec shows it in the new group's conversation after New group, and on group info
   after Add members. Recommendation: the shell holds the refused people once and draws the dialog and the invite sheet
   over that chat's conversation or group info, with their own view model scope, so the conversation module needs no
   group code and the link is dropped when the sheet closes.
   **Answer (owner, 2026-12-25):** recommendation taken; the owner asked for every open suggestion to be taken and EGM
   reviews kept.
8. **EGM review of part 2.** Recommendation: run it (owner's standing rule, 2026-12-25).
   **Answer (owner, 2026-12-25):** recommendation taken; the owner asked for every open suggestion to be taken and EGM
   reviews kept.

## Decided while building

None.
