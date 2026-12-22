# Intent: groups

**Status:** Accepted (owner, 2026-12-22)
**Triage:** [TR-065](../../triage.md) · **Raised by:** Owner · **Written:** 2026-12-22 by Claude, with the owner
**From:** [PRD §9.10](../../../PRD.md#910-groups-grp) F-GRP-1 to F-GRP-5;
[PRD §9.4](../../../PRD.md#94-composer-and-sending-cmp) F-CMP-5 (@mentions);
[PRD §11.4](../../../PRD.md#114-chat-info-contact-or-group), [§8](../../../PRD.md#8-information-architecture-and-navigation);
DESIGN §11 "GroupInfo", "GroupPerms", "NewGroupMembers", "NewGroupDetails", "InvitePreview", "ConvGroup",
"ComposerReply", `screens/GroupInfo-*.png`, `screens/GroupPerms-*.png`, `screens/NewGroupMembers-*.png`,
`screens/NewGroupDetails-*.png`, `screens/InvitePreview-*.png`
**Build order:** 22

<!-- Status becomes: Accepted (owner, YYYY-MM-DD) | Rejected (owner, date): reason | Superseded by change NNN.
     Why and for whom. No solution design, no file names. -->

## Problem

ZapFast shows groups and their messages, but nothing about a group can be seen or changed. There is no Group info:
the conversation's header takes no tap in a group (the owner's choice for item 21, until this item). So the owner
cannot see who is in a group or who runs it, read its description, make a group, add or remove people, make someone
an admin, change the group's name, photo or permissions, share or reset its invite link, or leave a group, without
picking up the primary phone. In the composer, typing `@` does nothing: a mention can be read in a received message
(item 9) but not written.

The core already does nearly all of the WhatsApp side. It keeps every group's member list, admins and creator,
description and permissions up to date from WhatsApp, and can create a group (a name, members and a photo), add
people (saying who WhatsApp refused and why: their privacy settings, a recent leave, a full group), make or dismiss
admins, remove people, rename a group, change its description and photo, change four of its permissions (edit
settings, send messages, add members, approve new members), get or reset its invite link, leave it, and send a
message with mentions, including `@all` for everyone (open to any member in a group of up to 32, to admins in a
larger one). Of these only a group's member ids, whether it is read-only and whether the owner left it cross the
bridge today, and sending text carries no mentions. Item 15 adds the invite preview and join.

What the core does not do, found on the core at the submodule's commit:

- **Invite via link as a member permission.** The core reads whether members may share the link, but cannot change
  it: its permission switches stop at the four above. DESIGN GroupPerms shows it as a fifth switch.
- **Pending join requests.** The core can turn "approve new members" on, but cannot list the people waiting or
  approve or reject them. With approval on and no list, requests could only be handled on the phone.
- **When a group was made.** DESIGN GroupInfo reads "Created by Jonas, 3 Mar 2024". The core knows the creator but
  does not pass the creation date on.
- **A timer when creating.** F-GRP-1 sets the disappearing timer on New group; the core's create command has no
  timer. It can set the timer on any chat once the group exists.

The PRD's words:

> **F-GRP-1** (P0): New group: pick members (searchable contact list with chips), then set the name, picture and
> disappearing timer (core `CreateGroup`).
>
> **F-GRP-2** (P0): Group info: name, description, picture (edit if allowed), member list with admin badges, and
> the participant count.
>
> **F-GRP-3** (P1): Admin actions: add or remove members, make or dismiss admins, edit the permissions toggles, and
> reset or share the invite link (core `ChangeGroupMember`, `SetGroupPermission`, `GroupInviteLink`).
>
> **F-GRP-4** (P0): Leave group; Exit and delete.
>
> **F-GRP-5** (P0): Join via invite link: preview the group (core `PreviewInvite`), then join (core `JoinInvite`).
> Handle `chat.whatsapp.com` links opened from other apps (intent filter).
>
> **F-CMP-5** (P0): @mentions in groups: an autocomplete popup filtered by member names.

F-GRP-5 is already written: item 15 owns opening invite links and the invite sheet with Join group, and item 21
owns "Join via invite link" in the FAB menu. This item adds nothing to joining; it adds the group's own link.

## Proposed outcome

- **New group.** The FAB menu and New chat gain New group (item 21 left the place for it). Step one picks members
  from item 21's contact list, with search, the A–Z scroller and the picked people as removable chips. Step two
  sets the name, an optional photo, the disappearing timer and the group's permissions, then Create group makes it
  and opens its conversation.
- **Group info.** Tapping a group conversation's header opens it: the photo (tap for the full view), name, "Group ·
  5 members", the description and who made it; Add and Search; "Media, links and docs" (item 21's screen) and
  Starred messages; Notifications (mute, item 17); the member list with "Admin" chips and You first; Exit group and
  Exit and delete, with confirmation.
- **Editing.** When the owner may edit the group's info, an edit button changes its name, description and photo.
- **Running a group.** As an admin: Add members (people WhatsApp refused are named, with why), a tap on a member to
  make or dismiss them as admin or remove them, Group permissions with its switches, and the invite link with Copy,
  Share and Reset. A member who is not an admin sees the link only when the group lets members share it.
- **@mentions.** Typing `@` in a group's composer opens a popup of its members, filtered as the owner types, with
  "Everyone" when the core allows `@all`; the picked name goes into the message as a mention and the person is
  notified as on WhatsApp.

The owner would notice it the first time they make a group, or find out who is in one, from ZapFast alone.

## Affected users and systems

- **Users:** the owner, on the OnePlus Nord CE 4 and the Moto, in their groups as a member or an admin.
- **Modules:** [05 Chat info, groups and contacts](../../system-review/05-chat-info-groups-and-contacts.md) (New
  group, Group info, Group permissions, the member actions), [02 Chat list and organization](../../system-review/02-chat-list-and-organization.md)
  (New group in the FAB menu), [03 Conversation and messaging](../../system-review/03-conversation-and-messaging.md)
  (the header tap in a group, the mention popup, sending and editing with mentions), [04 Media](../../system-review/04-media-voice-and-expressions.md)
  (picking and cropping a group photo), [10 Platform](../../system-review/10-platform.md) (the bridge's new commands
  and events, a possible fork change).
- **Outside systems:** WhatsApp's servers and every other member of the group. Everything here is seen by other
  people: a new group appears on its members' phones, adding, removing and promoting people shows as a system
  message to the whole group and notifies the person, a rename or new photo changes the group for everyone, a reset
  link stops working for everyone who has it, and leaving is announced to the group.

## Constraints

- **Documents now, build later** (owner, 2026-12-22): only the intent, spec and plan are written now. The plan's
  part 1 (bridge, data and core work, no screens) is written after the spec; part 2 (the screens) after the overhaul
  steps it touches. The build waits until the Material 3 Expressive overhaul is done, chiefly step 3a (the
  conversation and composer, TR-052, change 025: its top bar takes the header tap and its composer the mention
  popup) and step 3b (the chat list and shell, TR-053, change 026: the FAB, top bars and transitions). It is built in
  the owner's own Claude Code session.
- **Needs item 21** (TR-063, change 036, plan part 1 agreed): its contact list (New group's member picker), FAB menu
  and New chat (New group's place), profile photos (group photos and member avatars), Media, links and docs, contact
  info (a member's "View" opens it) and groups in common (each opens this item's Group info). Item 21's fork change
  (a contact's About) goes in before any fork change of this item; both touch the core's command list and worker, so
  this item's fork pull request is made on top of item 21's.
- **Work it meets** (checked 2026-12-22 on `main` and the open pull requests):
  - **Item 15** (TR-057, plan part 1 agreed) owns opening invite links, the invite sheet and joining. Group info's
    link is the same `chat.whatsapp.com` link; this item adds no second reader of it.
  - **Item 17** (TR-059, plan part 1 agreed) owns mute, clear and delete with their dialogs, the Groups filter, and
    deleting a left group from the chat list. Exit and delete reuses its delete.
  - **Item 18** (TR-060, plan part 1 agreed) owns in-chat search and the per-chat Starred screen, which Group info's
    Search and Starred open.
  - **Item 16** (TR-058, plan part 1 agreed) owns group notifications, including whether a mention notifies in a
    muted group; this item sends mentions and adds no notification.
  - **Item 13** (TR-055) owns the photo picker and camera; the group photo uses them.
  - **Item 10** (merged) and **item 11** (TR-049, change 022, open PRs 69 and 74): the composer and editing a sent
    message. A mention typed into an edit keeps working as a mention; message info in a group (item 11) reads
    members by the same names rule.
  - **Item 20** (TR-062, plan part 1 agreed): polls in groups; nothing in common beyond the member names.
  - **Item 19** (TR-061): nothing in common.
  - **Written in parallel:** item 23 (disappearing messages, lock chat; its timer choices are the ones New group
    offers), item 24 (Updates: channels are not groups and get no Group info), item 25 (voice calls). Group calls
    are P2 (item 31), so Group info's Voice and Video buttons wait for item 31.
- **The real account.** Every change here is seen by other people. Hands-on runs make and change only a test group
  that the owner names for that run, with only the people the owner names in it; never add, remove, promote or
  dismiss anyone, rename, change the photo, change a permission, reset a link or leave a real group unless the owner
  asks for that action in that run (CLAUDE.md "Safety"). CI and screenshot tests use `FakeCoreBridge` and DESIGN §12
  sample data only.
- **What must not change:** how group messages, sender names and received mentions read today (items 9 and 10); the
  chat list's rows and order; the layering rules (TRD §6.2).
- Bundle any fork change into one fork pull request and move the core once (questions 2 to 4 decide whether there is
  one). Everything else is in the core's `core` feature today, which the spec confirms command by command.
- Group names, descriptions, members, numbers, photos and invite links never go into logs, fixtures, screenshots or
  commits (PRD F-SEC-8). An invite link lets anyone join, so it is treated like a secret in logs.

## Open questions

For the owner, in one message. Each has a recommendation.

1. **What Group info has now.** Recommendation: photo, name, "Group · N members", description, who made it; Add and
   Search; Media, links and docs; Starred messages; Notifications (mute); members with "Admin" chips and You first;
   Exit group and Exit and delete. Left for their items, not shown until then: Voice and Video (item 31, group
   calls), Disappearing and Lock chat (item 23), Export chat (item 27).
   **Answer (owner, 2026-12-22):** yes.
2. **"Created by … on …".** The core knows the creator but not the date. Add the date in a small fork change, or show
   "Created by Jonas" alone? Recommendation: add it to the fork pull request if question 3 or 4 makes one anyway;
   otherwise show the creator alone and leave the core as it is.
   **Answer (owner, 2026-12-22):** yes.
3. **"Invite via link" for members.** DESIGN GroupPerms has it as a switch; the core reads it but cannot change it.
   Add it to the core (fork change), or drop the switch? Recommendation: add it, so ZapFast's permission switches
   match WhatsApp's.
   **Answer (owner, 2026-12-22):** yes.
4. **Pending join requests.** With "Approve new members" on, people asking to join wait for an admin; the core can
   turn approval on but cannot list, approve or reject them. Add that to the core and show "Pending requests" in
   Group info for admins? Or keep the switch and say "Approve requests on your phone"? Recommendation: add it, in the
   same fork pull request, if the WhatsApp library under the core supports it (the spec checks); otherwise the note.
   **Answer (owner, 2026-12-22):** yes.
5. **Disappearing timer on New group.** F-GRP-1 asks for it; item 23 owns the Disappearing screen. Offer the timer
   on New group (Off, 24 hours, 7 days, 90 days), set right after the group is made, with item 23 reusing the same
   choices? Recommendation: yes; if setting it fails, the group stays and the owner is told.
   **Answer (owner, 2026-12-22):** yes.
6. **Permissions on New group.** DESIGN NewGroupDetails has a "Group permissions" row. Let the owner set them before
   creating, applied one by one right after the group exists (the core can set them only on a made group)?
   Recommendation: yes, with WhatsApp's defaults preset, and any switch that fails named afterwards.
   **Answer (owner, 2026-12-22):** yes.
7. **People WhatsApp will not add.** When someone's privacy settings stop them being added, WhatsApp offers to send
   them the invite link. Offer "Invite via link" for them, which sends the link in each person's own chat only when
   the owner taps Send? Recommendation: yes; nothing goes out without that tap.
   **Answer (owner, 2026-12-22):** yes.
8. **Leaving.** Recommendation: Group info ends with Exit group (the chat stays, read-only, as WhatsApp keeps it)
   and Exit and delete (leaves, then deletes the chat on every linked device with item 17's delete), each with its
   own confirmation. An admin who is the last admin gets WhatsApp's own rule (it picks a new admin); no extra step.
   **Answer (owner, 2026-12-22):** yes.
9. **Member actions.** A tap on a member opens a sheet: Message, View (contact info, item 21), and for admins Make
   group admin or Dismiss as admin and Remove (with confirmation). Nothing for the owner's own row or the creator,
   as the core rules. Recommendation: yes.
   **Answer (owner, 2026-12-22):** yes.
10. **What a non-admin sees.** Hide what the owner may not do (the edit button when only admins edit, Add members,
    Group permissions, the link when members may not share it) rather than show it disabled? Recommendation: hide,
    as WhatsApp does, with a line under the description saying "Only admins can edit this group's info" when locked.
    **Answer (owner, 2026-12-22):** yes.
11. **Mentions.** The popup lists members by the F-CON-1 names rule, filtered by name as the owner types, the owner
    left out, and "Everyone" first when the core allows `@all` (any member in a group of up to 32, admins in larger
    ones). A mention survives editing the message. Recommendation: yes.
    **Answer (owner, 2026-12-22):** yes.
12. **Group photo.** Pick from item 13's photo picker or camera, crop to a square in ZapFast, and Remove photo when
    there is one. Recommendation: yes.
    **Answer (owner, 2026-12-22):** yes.
13. **Hands-on runs.** Recommendation: make one test group for the run with only the test contact you name for it;
    do every action there (edit, photo, permissions, admin, remove and add back the test contact, link copy, share
    and reset, mentions, Exit group), then Exit and delete it at the end. The invite link is shared only to your own
    chat ("You"). No real group is touched.
    **Answer (owner, 2026-12-22):** yes.

## Revisions

- 2026-12-22: the owner's answers recorded under each question (yes to every recommendation); the owner
  answered "proceed with your suggestions on all" in the chat.
- 2026-12-22: accepted by the owner.
