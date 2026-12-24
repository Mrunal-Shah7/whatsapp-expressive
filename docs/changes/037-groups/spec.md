# Spec: groups

**Status:** Accepted (owner, 2026-12-24)
**EGM review:** spec 2026-12-24: 0 blocker, 21 major, 24 nit; 36 fixed, 0 contested, 0 escalated, 9 declined
**Triage:** [TR-065](../../triage.md) · **Intent:** [intent.md](intent.md) · **Written:** 2026-12-22
**From:** [PRD §9.10](../../../PRD.md#910-groups-grp) F-GRP-1 to F-GRP-5;
[PRD §9.4](../../../PRD.md#94-composer-and-sending-cmp) F-CMP-5;
[PRD §11.4](../../../PRD.md#114-chat-info-contact-or-group),
[§8](../../../PRD.md#8-information-architecture-and-navigation);
[DESIGN](../../design/DESIGN.md) [§11](../../design/DESIGN.md#11-per-screen-specifications) "GroupInfo",
"GroupPerms", "NewGroupMembers", "NewGroupDetails", "ConvGroup", "ComposerReply", DESIGN §15 row 14 ·
[build order](../../README.md#build-order) item 22
**Modules:** [05 Chat info, groups and contacts](../../system-review/05-chat-info-groups-and-contacts.md),
[02 Chat list and organization](../../system-review/02-chat-list-and-organization.md),
[03 Conversation and messaging](../../system-review/03-conversation-and-messaging.md),
[04 Media, voice and expressions](../../system-review/04-media-voice-and-expressions.md),
[10 Platform](../../system-review/10-platform.md)

<!-- Status becomes: Accepted (owner, YYYY-MM-DD) | Superseded by change NNN.
     EGM review becomes the result line written by the egm-gate skill, or: skipped (role, YYYY-MM-DD): reason.
     It must be one of those two before the status is Accepted.
     Behaviour as a user or caller sees it. How to build it belongs in plan.md. -->

## Summary

The owner can make and run WhatsApp groups from ZapFast. New group picks members, then sets the name, photo,
disappearing timer and permissions. Tapping a group's header opens group info: the photo, name, description, who
made it and when, the members with their admin chips, media and starred messages, mute, and Exit group or Exit and
delete. Whoever may edit the info changes its name, description and photo, whoever may add people adds them, and
whoever may share the link shares it; admins also remove people, make or dismiss admins, change the permissions,
reset the link and answer join requests. In a group's composer, typing "@" opens a list of members to mention.

## Words used here

- **From [spec 036](../036-contacts-and-new-chat/spec.md#words-used-here):** the owner, the core, the fork, the
  bridge, the fake core, the primary phone, this device, the viewer, the local database, the list, connected, the
  mute dialog, the clear and delete dialogs, the number check, the invite sheet, a person's name and their first name
  (the PRD F-CON-1 rule), a privacy id, the "You" chat, ZapFast desktop, a saved contact, a person's chat, the test
  contact chat, design words, and the numbering of items, step 3a and step 3b. **Contact info** and **Media, links
  and docs** are spec 036's screens; **New chat** and **the FAB menu** are its new-chat screen and the new-chat
  button's menu. In short: Clover and Cookie9 are DESIGN §5's avatar shapes (the number is the size in dp); step 3a
  and step 3b are build-order rows 3a (the conversation's look) and 3b (screens and motion), which own the top bar,
  the composer and the transitions this spec uses.
- **Items and changes:** build-order items named here and their changes: item 10, the composer
  ([change 018](../018-composer/spec.md)); item 11, message actions; item 13, media send
  ([change 028](../028-media-send/spec.md)); item 15 ([change 030](../030-share-and-links/spec.md)); item 16,
  notifications ([change 031](../031-message-notifications/spec.md)); item 17, chat list actions
  ([change 032](../032-chat-list-actions/spec.md)); item 18, search and starred
  ([change 033](../033-search-and-starred/spec.md)); item 21 ([change 036](../036-contacts-and-new-chat/spec.md)).
  [Change 007](../007-onboarding/spec.md) is linking and [change 016](../016-conversation/spec.md) the conversation.
- **An admin:** a member WhatsApp lists as admin. **The creator** is WhatsApp's super admin, the person who made the
  group; the creator is also an admin.
- **May edit the info:** the owner is an admin, or the group lets every member edit its settings (the core's
  `can_edit_info`). **May manage:** the owner is an admin (the core's `can_manage_group`). **May share the link:**
  the owner is an admin, or the group lets every member share it (the core reads this setting today; changing it is
  the fork change). **May add people:** the owner is an admin, or the group lets every member add people.
- **The test group:** the group the owner makes for a hands-on run, with only the test contact in it (intent
  question 13). Its members' names and numbers never go into the repository.
- **Spec question N** is a question in this spec's "Questions for the owner"; **intent question N** is one in
  [the intent](intent.md).
- **EGM review:** the project's fresh-reader review of a document before its approval (SDLC-GUIDE §6.7).

## Decisions taken from the intent

- Group info has the rows listed under "Group info"; Voice and Video (item 31), Disappearing and Lock chat (item 23)
  and Export chat (item 27) are added by their items and not shown before (intent question 1).
- "Created by {name}, {date}" through the fork change (intent question 2).
- The "Invite via link" member permission, through the fork change (intent question 3).
- Pending join requests listed for admins, with Approve and Reject, through the fork change: the WhatsApp library
  under the core can list, approve and reject them and reports new ones (intent question 4; see "Concerns").
- New group offers the disappearing timer (Off, 24 hours, 7 days, 90 days) and the permissions (intent questions 5 and
  6; changed by spec question 6). The intent said both are set right after the group is made; the WhatsApp library can
  put the timer and three of the permissions in the create request itself, so this spec sends them with it and sets
  only the other two right after (spec question 6).
- People WhatsApp will not add because of their privacy settings are offered the invite link, sent only on the
  owner's Send (intent question 7).
- Exit group and Exit and delete, each confirmed (intent question 8). The intent's "leaving is announced to the
  group" is corrected here: WhatsApp now tells only the group's admins when someone leaves, as its own leave dialog
  says; AC-28 checks it on the primary phone.
- The member sheet: Message, View, and for an owner who may manage, Make group admin or Dismiss as admin, and Remove
  (intent question 9).
- What the owner may not do is hidden, not disabled (intent question 10).
- Mentions by the F-CON-1 names, "Everyone" where the core allows it, kept when editing (intent question 11).
- A group photo from item 13's picker or camera, cropped square, or removed (intent question 12).
- Hands-on runs only in the test group (intent question 13).

## Slices

The plan may build these one after another; each works without the next. (Slices are not the plan's part 1 and
part 2, which split bridge and data work from screens.)

- **Slice A, group info:** the header tap, group info with its members, the member sheet's Message and View, Exit
  group and Exit and delete.
- **Slice B, editing:** the name, description and photo.
- **Slice C, running a group:** Add members, the member sheet's admin actions, Group permissions, the invite link,
  inviting people WhatsApp would not add, and join requests.
- **Slice D, New group.**
- **Slice E, mentions.**

Slices A and E need no fork work and can be built before the fork pull request merges; until then group info shows
"Created by {name}" without the date, as "Group info" allows.

## What will change

### Opening group info (slice A)

- **The header:** in a group conversation, a tap on the top bar's avatar, name and members line opens group info
  (step 3a's top bar; spoken "Group info"). Spec 036's rule that a group's header is not tappable ends here.
- **Also from** the chat list's long-press menu where step 3b offers "Group info", and from a group's notification
  shortcut where item 16 offers one; neither is added by this item.
- **Transition:** the avatar moves to the hero as a shared element on step 3b's shared X axis; fade only under
  reduced motion (as spec 036's contact info).
- **A group the owner has left** opens group info too, read-only: everything that acts on the group is left out
  (see "A left group").

### Group info (slice A)

DESIGN GroupInfo, top to bottom:

- **Top bar:** back; the edit button (`edit`, spoken "Edit group") when the owner may edit the info; an overflow
  menu (`more_vert`, spoken "More options") with **Group permissions**, shown when the owner may manage.
- **Hero:** the group's photo as a Clover 132 avatar, or the group icon in `tertiaryContainer` when it has none
  (spec 036's photo rules: initials are never shown for a group). With a photo, a tap opens the full view as spec
  036's contact info does, clipped to Clover, with the group's name above it.
- **Name** in `headlineMedium`, wrapping to two lines, then cut with "…". Under it in `bodyMedium`: "Group · 5
  members" ("Group · 1 member").
- **Description card** (`surfaceContainerHigh`, radius 24): the description as plain text with links tappable as in
  a message, up to 3 lines with "more" to expand; then, in `bodySmall` `onSurfaceVariant`, **"Created by Ada, 3 Mar
  2024"** (the creator's name; "Created by you" when it is the owner; "Created 3 Mar 2024" when the creator is not
  known; the date in the phone's medium date format; the line left out when the date is not known).
  - With no description: the card reads **"Add group description"** as a text button when the owner may edit the
    info (it opens Edit group with the description field focused), and holds only the created line otherwise.
  - When only admins may edit and the owner is not one, a line under the card reads **"Only admins can edit this
    group's info"** (intent question 10).
- **Actions:** a connected button group, 72 dp tall on `surfaceContainerHigh` with `primary` icons (DESIGN §15 row
  14): **Add** (`person_add`), shown when the owner may add people, opening Add
  members; and **Search** (`search`), opening item 18's search in this chat. Voice and Video join with item 31.
- **Media, links and docs** and its carousel, as spec 036 draws it in contact info, for this group's chat.
- **Starred messages** (`star`), opening item 18's Starred screen for this chat.
- **Notifications** (`notifications`), as spec 036's row and dialogs, for this group.
- **Pending requests** (slice C; `how_to_reg`): for an owner who may manage, when the group has at least one join
  request: "Pending requests" with the count at its end ("3"). It opens the requests screen.
- **Members:** a header **"5 members"** ("1 member") with a search button (`search`, spoken "Search members") when
  there are more than 10. Then a segmented list:
  - **Add members** (`person_add` in a 40 dp `primary` circle), when the owner may add people;
  - **Invite via link** (`link` in a 40 dp `primary` circle), when the owner may share the link, opening the invite
    link screen;
  - one row per member: the 40 dp avatar, the name, and an **"Admin"** chip (`secondaryContainer`) at its end for an
    admin.
- **Member rows' second line** (spec question 2): the formatted number for a member who is not a saved contact,
  under a name that is then their "~profile name" or their number; nothing for a saved contact. A member known only
  by a privacy id shows "~profile name" or "Unknown" and no number.
- **Order:** "You" first, then the admins, then everyone else; within each, saved contacts A to Z by spec 036's
  New chat order, then people who are not saved, by name.
- **Member search:** the search button turns the header into a field "Search members", matching names and numbers
  as spec 036's New chat search does; the Add members and Invite via link rows hide while a search is typed; "No
  members match “{query}”" when none does.
- **Long groups:** the list shows every member (see "Large groups" under "Rules and edge cases").
- **Last,** a segmented list in `error`:
  - **Exit group** (`logout`), while the owner is a member;
  - **Exit and delete** (`delete`), while the owner is a member; **Delete group** (`delete`) once they have left.
- **Live:** a rename, a new photo or description, members joining, leaving, promoted or demoted, a permission change
  and new media sent by anyone update the screen in place. When the owner is removed from the group, the screen
  becomes the left group's.

### The member sheet (slices A and C)

- **A tap on a member's row** opens a bottom sheet with the member's avatar, name and number (or "~profile name")
  at its top, and these rows:
  - **Message {first name}** (`chat`): opens the person's chat, new and empty if they never talked (as spec 036's
    New chat does);
  - **View {first name}** (`person`): opens their contact info (spec 036);
  - **Make group admin** (`add_moderator`) for a member who is not an admin, or **Dismiss as admin**
    (`remove_moderator`) for one who is, when the owner may manage;
  - **Remove {first name}** (`person_remove`, in `error`), when the owner may manage.
- **None of the admin rows** show for the owner's own row (which opens nothing) or for the creator's row, as the
  core's `Roles::changes` rules require.
- **Make group admin** and **Dismiss as admin** happen on the tap; the row shows a loading indicator, the sheet
  closes when WhatsApp agrees, and a snackbar reads "{first name} is now an admin" or "{first name} is no longer an
  admin".
- **Remove** asks "Remove {first name} from {group name}?" with "Cancel" and "Remove" (in `error`); once WhatsApp
  agrees the row goes and a snackbar reads "{first name} removed".
- **Failures,** for these three and every other admin action in this spec (the core's `group_admin::Failure`):
  - not connected: "Connect to WhatsApp to change this group." and nothing sent;
  - refused: "You can't make this change. You may no longer be an admin." ("You can no longer add people to this
    group." for an owner who is not an admin and was adding people); the core then reads the group again, so the
    screen stops offering it;
  - rate limited: "Too many changes at once. Try again in a few minutes.";
  - no answer in time (the plan sets the wait): "WhatsApp didn't answer. Check the group before trying again.";
  - anything else: "Couldn't change this group. Try again."
- **The first name** in these rows, dialogs and snackbars is cut at 20 characters with "…", and the group name at
  40, as spec 036 cuts names.

### Leaving (slice A)

- **Exit group** asks "Exit {group name}?" with "Only group admins will be notified that you left the group." and
  "Cancel" and "Exit" (in `error`). On Exit the row shows a loading indicator; once WhatsApp agrees, group info
  becomes the left group's and the conversation shows change 018's "You're no longer in this group." in place of
  the composer. The chat stays in the list.
- **Exit and delete** asks "Exit and delete {group name}?" with "You'll leave the group and its messages will be
  deleted on this device and on your phone." (what item 17's delete dialog says it deletes) and "Cancel" and "Exit and
  delete" (in `error`). It leaves first, then
  deletes the chat with item 17's delete once the group is left; ZapFast then returns to the chat list. When leaving
  works and the delete does not, or ZapFast stops between the two, the group stays in the list as left (with item
  17's delete failure words when the delete failed).
- **Delete group** (a left group) opens item 17's delete dialog for this chat. Item 17's "Exit this group first to
  delete it" stays, unchanged, for groups the owner is still in.
- **The last admin:** leaving is allowed; WhatsApp picks a new admin. No extra step.
- **Failures:** "Connect to WhatsApp to leave this group." when not connected; "Couldn't leave the group. Try
  again." otherwise (spec question 1: the fork's typed result says which).

### A left group (slice A)

- Group info shows the hero, name, "Group · You're no longer a member" in place of the count, the description card,
  Media, links and docs, Starred messages, the members as last known (no Add members or Invite via link rows, rows
  open only Message and View), and Delete group. No edit button, overflow (it holds only Group permissions), Add,
Notifications or Pending requests.

### Editing (slice B)

- **Edit group** opens from the edit button (and "Add group description"): a screen titled "Edit group" with the
  photo (Clover 140, a `photo_camera` badge, spoken "Change group photo"), **Group name** (the field with an emoji
  button and a counter "14 / 100") and **Description** (multi-line, a counter shown within 100 characters of the
  limit, for example "2,000 / 2,048"), and **Save** in the top bar.
- **Name:** may not be blank; the limit is 100 characters; typing past it is not accepted. **Description:** may be
  empty (that removes it); the limit is 2,048 characters. Both count Unicode code points, as the core counts a group
  name today, so an emoji may count as two; the counters count the same way.
- **Save** sends only what changed (the name, the description, or both), shows a loading indicator, and returns to
  group info once WhatsApp agrees to everything sent. A part that fails keeps the screen open with that part's
  words under its field: "Couldn't change the name. Try again." or "Couldn't change the description. Try again.";
  a refusal reads "Only admins can edit this group's info." and the core reads the group again.
- **Leaving** with changes asks "Discard changes?" with "Keep editing" and "Discard".
- **The photo** (intent question 12): a tap on it opens a sheet with **Take photo** (item 13's camera), **Choose from
  gallery** (item 13's photo picker) and, when the group has a photo, **Remove photo** (in `error`). A picked photo
  opens item 13's crop editor locked to a square (with its Rotate and Reset, "Cancel" and "Done"); Done sends it at
  once, not on Save, and Discard on Edit group does not undo a photo already sent. The picture sent is a square JPEG
  of at most 640 pixels, encoded again from its pixels so no location or camera details go with it, as the core
  already makes group pictures; Edit group and New group pass it the same way. The hero shows a loading indicator
  until WhatsApp agrees, then the new photo; Remove photo asks "Remove group photo?" with "Cancel" and "Remove".
  Failures: "Couldn't change the group photo. Try again." and "Couldn't remove the group photo. Try again."; a refusal
  reads "Only admins can edit this group's info."
- **Not connected:** the screen opens; Save and the photo say "Connect to WhatsApp to edit this group." and send
  nothing.
- **Changes made elsewhere** while the screen is open: a field the owner has not touched takes the new value; a
  field they have touched keeps theirs, and Save writes it over the other change, as WhatsApp does.

### Add members (slice C)

- **Add members**, for an owner who may add people, opens a picker like New group's step one (below), titled "Add
  members", with the group's current members shown ticked and greyed, "Already in the group" on their second line, and
  not removable. **Add** (FAB 72, `check`, spoken "Add members") is enabled once one person is picked.
- **Add** sends one request; the FAB shows a loading indicator. When WhatsApp answers:
  - everyone added: the picker closes, group info shows them, and a snackbar reads "Ada added" or "3 people added";
  - some refused: the picker closes and a dialog lists them by reason (the core's `group_admin::Refusal`), one
    section each: **"Their privacy settings don't let you add them"**, **"They left recently and can't be added back
    yet"**, **"The group is full"**, **"Couldn't add them"**. Under the privacy section, when the owner may share
    the link, **Invite via link** (see "Inviting people WhatsApp won't add"); the dialog closes with "OK".
- **The group's size:** WhatsApp sets the limit; past it the core answers "The group is full" for the rest.
- **Failures:** as the member sheet's.

### Group permissions (slice C)

DESIGN GroupPerms, opened from the overflow for an owner who may manage:

- **"Members can"**, a segmented list of switches, each with a supporting line:
  - **Edit group settings**, "Name, photo, description and disappearing messages" (the core's `EditInfo`);
  - **Send messages**, "Send messages in this group" (`SendMessages`);
  - **Add other members**, "Add people to this group" (`AddMembers`);
  - **Invite via link** (spec question 3: the design's "Invite via link or QR" without QR), "Let members see and
    share the group's invite link" (the fork's new permission).
- **"Admins"**: **Approve new members**, "Admins must approve anyone who asks to join" (`ApproveMembers`).
- **A switch change** is sent at once; the switch moves to its new place and shows a small loading indicator; it
  stays there once WhatsApp agrees and moves back with the member sheet's failure words when it does not.
- **Turning Approve new members off** with requests waiting asks "Turn off approval?" with "Everyone waiting will be
  added to the group." and "Cancel" and "Turn off". That WhatsApp then adds them is its behaviour as this spec
  understands it; the fork's tests confirm it, and if it does not, the dialog is dropped.
- **The invite link card** of the design is not on this screen; it is on the invite link screen, which this screen
  links to with an **Invite link** row (`link`, `chevron_right`).

### The invite link (slice C)

- **Opened from** Invite via link in group info: a screen titled "Invite via link" with the group's avatar and name,
  then the link in `bodyLarge` (`primary`), and the text "Anyone with WhatsApp can follow this link to join this
  group. Only share it with people you trust."
- **The link** is asked for when the screen opens; until it arrives the line shows a loading indicator. ZapFast holds
  it in memory only while this screen or the invite sheet is open, and never in logs, fixtures, screenshots or
  settings; a message the owner sends with the link is kept like any other message.
- **Copy link** (tonal, `content_copy`): copies the link, marked sensitive so Android's clipboard preview hides it
  (as change 007's code), and shows "Link copied" below Android 13, which shows no notice of its own.
- **Share link** (tonal, `share`): opens Android's share sheet with the text "Join my WhatsApp group {group name}:
  {link}"; ZapFast itself sends nothing.
- **Reset link** (text button in `error`), for an owner who may manage: asks "Reset this link?" with "The current
  link will stop working. Anyone who has it won't be able to join with it." and "Cancel" and "Reset link". Once
  WhatsApp agrees the new link shows and a snackbar reads "Link reset".
- **Failures:** the link line reads "Couldn't get the link." with **Try again**; not connected: "Connect to WhatsApp
  to see this group's link."; refused: "Only admins can see this link." and the screen closes after the snackbar.

### Inviting people WhatsApp won't add (slice C, intent question 7)

- **Invite via link** in the add dialog (and New group's equivalent) opens a sheet titled "Invite via link" listing
  the people refused for privacy, each ticked, and a preview of the message, the same text as Share link: "Join my
  WhatsApp group {group name}: {link}", with **Send** (spoken "Send invite link"). Until the link arrives the preview
  shows a loading indicator and Send is off; the invite link screen's failure words show when it cannot be had. A
  refused person known only by a privacy id is listed when a chat can be made for them, and left out otherwise.
- **Send** sends that message as an ordinary text message in each ticked person's chat (made on this device if it
  is not there), one message each, through the same send path as any text message, with no limit on the count
  (spec question 4). Nothing is sent before Send. The sheet then closes with "Invite
  sent to Ada" or "Invite sent to 3 people".
- **A send that fails** follows item 10's failed-message rules in that chat (a failed message stays in the chat with
  a retry); the sheet's snackbar still counts only
  the sends that went out.
- **Without the link:** when the owner may not share the link, the privacy section has no Invite via link.

### Join requests (slice C, intent question 4)

- **The requests screen**, titled "Pending requests", lists each person asking to join, newest first: avatar, name
  (their number when not saved), and when they asked ("2 hours ago", "Yesterday"); each row has **Reject** (text
  button) and **Approve** (tonal).
- **Approve** adds the person to the group once WhatsApp agrees, and the row goes with a snackbar "{first name}
  added"; **Reject** removes the row with "Request rejected". The row shows a loading indicator meanwhile.
- **When requests are read:** each time group info opens for an owner who may manage, while connected, and again
  whenever the core reports that the group's requests changed (someone asked, cancelled, or another admin answered).
  While not connected, group info leaves the Pending requests row out; no count is kept.
- **A person whose request another admin answered** goes from the list without a snackbar.
- **Failures:** per row, the member sheet's failure words; WhatsApp's per-person answer for a request that no
  longer exists reads "This request was already answered" and the row goes.
- **No notification** is shown for a new request (spec question 5); the count shows in group info.

### New group (slice D)

- **Opened from** the FAB menu (item 21's menu gains **New group**, `group_add`, as its second item, after New chat)
  and New chat's top rows (a **New group** row, `group_add`, above New contact).
- **Step one, members** (DESIGN NewGroupMembers): top bar with back, the title "New group" and the subtitle "Add
  members" or "3 of 214 selected"; the picked people as removable chips (avatar, first name, `close`, spoken "Remove
  {name}") in a row that scrolls sideways, newest at the end; the search field "Search name or number"; then item 21's
  contact list (saved contacts A to Z, letter headers, the fast scroller), each row with a checkbox. A tap on a row
  ticks or unticks it, with the light tick haptic (`SEGMENT_TICK`, DESIGN §8). The owner is not listed. **Next** (FAB
  72, radius 24, `arrow_forward`, spoken "Next") shows once one person is picked.
- **A number typed** in the search that no contact has offers "Add +91 98765 43210" as the first row, checked with
  item 15's number check as spec 036's "Message a number" is, with the same words; once on WhatsApp it is added
  using the number WhatsApp returns, and shown by that number.
- **Step two, details** (DESIGN NewGroupDetails): back, the title "New group"; the photo placeholder (Cookie9 140,
  `add_a_photo`, "Add group photo"), which opens Edit group's photo sheet (without Remove photo until one is picked,
  then with it, which only unpicks it); **Group name** (required, emoji button, counter "0 / 100"); a segmented list
  with **Disappearing messages** ("Off", or the chosen time) and **Group permissions** (`chevron_right`, no summary,
  as DESIGN draws it); **Members · 3** with
  the picked people's avatars in a row; and **Create group** at the bottom, above the keyboard, enabled once the
  name is not blank.
- **Disappearing messages** (intent question 5) opens a dialog with Off, 24 hours, 7 days and 90 days; Off is the
  default. Item 23 reuses these choices.
- **Group permissions** (intent question 6) opens the Group permissions screen's switches for the new group, with
  the defaults the WhatsApp library gives a new group: members may edit the settings, send messages and add other
  members; only admins invite via link; approval off. Nothing is sent from this screen.
- **Create group** shows a loading indicator in the button and asks the core to make the group with the name, the
  members, the photo, the timer, and the Add other members, Invite via link and Approve new members switches (spec
  question 6: the fork passes these in WhatsApp's create request). Exactly the other two are set afterwards; the
  three in the request have no second path. Then:
  - **Made:** the group's conversation opens over the chat list. Right after, ZapFast sets Edit group settings and
    Send messages when the owner turned either off (WhatsApp's create request has no place for them), one by one, as
    Group permissions does. When these work nothing more is said; when any fails, a snackbar in the conversation
    names them: "The group was made, but these settings didn't change: Send messages. Change them in group info."
    The photo is sent with the request; when only the photo fails, the group stays and the snackbar names "Group
    photo" with the settings.
  - **Made, some people not added:** the conversation opens and Add members' refusal dialog shows the refused people
    by reason, with Invite via link.
  - **Not made** (the core's `CreateFailure`): the screen stays with the words under the button: not connected,
    "Connect to WhatsApp to make a group."; rate limited, "You've made too many groups recently. Try again later.";
    not accepted, "WhatsApp didn't accept this group. Check the name and members."; refused, "WhatsApp didn't let
    this account make a group."; anything else, "Couldn't make the group. Try again."
  - **No answer in time:** "WhatsApp didn't answer. Check your chats before trying again. The group may have been
    made." If the core then reports this request's group while the screen is open, it goes on as Made, follow-up
    settings included. Once the screen has closed, a late group just appears in the chat list, with WhatsApp's
    defaults for the two follow-up settings.
- **Two Create taps** send one request. **Leaving** step two with a name typed or a photo picked asks "Discard this
  group?" with "Keep editing" and "Discard"; step one keeps the picked people while the owner moves between the steps.

### Mentions (slice E)

- **The popup** (DESIGN ComposerReply; F-CMP-5): in a group the owner may send in, typing "@" at the start of the
  text or after a space or new line opens a popup above the composer: rows 48 dp, radius 16, at most 4 visible and
  then scrolling, the first highlighted (`secondaryContainer`). Each row is the member's 32 dp avatar and name.
- **Who is listed:** the group's members by the F-CON-1 names, the owner left out, in group info's order. As the
  owner types after "@", the list keeps members whose name has a word starting with what is typed, ignoring case and
  accents (as spec 036's search), or whose number contains the typed digits. A space keeps the popup open while what
  is typed still matches a name ("@Ada L" finds "Ada Lovelace").
- **"Everyone"** (`groups`) is the first row, when the core allows mentioning everyone (any member who may send in a
  group of up to 32 members, admins in a larger one, the core's `can_mention_everyone`), and when what is typed is a
  prefix of "all" or "everyone" or nothing.
- **Picking a row** replaces "@" and the typed letters with "@{name} " as a mention, shown in `primary` and weight 600
  as DESIGN ConvGroup draws `@You`; picking Everyone puts "@all " as a mention. The popup closes when a row is picked,
  when what is typed matches no one, when the cursor leaves the "@" word, and on system back (which then does not
  leave the conversation).
- **A mention is one unit:** backspace at its end removes the whole "@{name}"; typing inside it turns it back into
  plain text. Pasted text holds no mentions.
- **Sending:** the message goes with its mentions, so each mentioned person is notified as on WhatsApp, and everyone
  in the group for "@all". As WhatsApp and the core's desktop composer do, the text sent carries "@" and each person's
  number or privacy id, with the list of mentioned ids; ZapFast shows names in their place. The conversation shows the
  sent message's mentions as received ones are shown today.
- **Editing** a message with mentions (item 11) keeps them: the edit field turns each "@" and id back into the
  person's name as a mention, and a removed one is no longer sent.
- **Replying** to a message keeps the popup working; quoting adds no mention.
- **1:1 chats** have no popup; "@" is plain text there.
- **TalkBack:** the popup is announced as "{n} suggestions"; each row reads "{name}, mention"; the highlighted row is
  the first in reading order.

### Accessibility (all slices)

- Spoken labels are given where each control is listed. Member rows read "{name}, admin" for an admin. Switches read
  their label and state.
- At 200 % text, rows grow taller and names wrap to two lines before "…"; the action buttons stack their labels under
  the icons; the chips row grows taller. Right to left mirrors every screen.
- Rotation keeps the picked members, typed name and description, the chosen timer and permissions, the crop, the
  member search and the scroll position.

### Screens with no design of their own

DESIGN draws no image for these; each is built from DESIGN's components and tokens only, and the owner reviews its
screenshots: **Edit group** (a top app bar, outlined text fields, the Clover avatar), **Add members** (New group's
step one), **Invite via link** (a top app bar, tonal buttons, a text button), **Pending requests** (list rows with a
text and a tonal button), **the member sheet**, **the photo sheet** and **the invite sheet** (modal bottom sheets
with list rows), and the dialogs (DESIGN's basic dialog).

### Bridge (module 10)

What a caller sees; the plan says how.

- **Slice A:** each group chat carries what group info needs: the description, the info-locked flag, whether
  members may add people and share the link, whether approval is on, the admins and the creator, the created time
  (fork), and whether the owner has left. Commands to leave a group; item 17's delete is reused.
- **Slice B:** commands to change a group's name, description and photo (the cropped picture, or none to remove),
  and the fork's typed answer to each (spec question 1).
- **Slice C:** commands for the invite link (and reset), adding members, setting a permission (the fork adds
  "share link"), making or dismissing an admin and removing a member, with their events; the fork's commands to list
  a group's join requests and to approve or reject some, with their events, and an event that a group's requests
  changed.
- **Slice D:** a command to make a group (name, members, an optional cropped picture, the timer and the three
  permissions the create request takes) and its event, with the people not added; then the permission command for
  the other two.
- **Slice E:** sending a text and editing one carry the mentioned ids (the core's `SendText` and `EditText` already
  take them); the members' names come from the chat's members and the known names.
- **The fork change** (intent questions 2, 3 and 4; spec question 1), one fork pull request: the group's created
  time kept from its metadata; the "share link" permission; join requests listed, approved and rejected, and
  "requests changed" on WhatsApp's request notifications; typed answers for name, description and photo changes and
  for leaving; the timer and three permissions in the create request (spec question 6). Nothing else in the fork
  changes.
- The fake core does each of these, including refusals, every failure kind, not connected and late answers.

## What will not change

- **Joining from an invite link** (the invite sheet) is item 15's; **Join via invite link** in the FAB menu is item
  21's.
- **Voice and video calls in groups:** item 31. **Disappearing messages and Lock chat rows in group info:** item 23
  (this item only sets the timer when making a group). **Export chat:** item 27.
- **Communities, announcement sub-groups, polls in groups** (item 20) and **reporting a group:** not offered.
- **Notifications** for mentions and join requests: item 16's rules stay (a muted group stays silent when the owner
  is mentioned, spec 031).
- **The F-CON-1 name rule, the chat list's rows, item 17's mute, clear and delete and its refusal snackbar:**
  unchanged.
- **The received-mention display** in bubbles (change 016): unchanged.
- **Permissions:** no Android permission added (the camera and picker are item 13's). **Settings:** none added.

## Rules and edge cases

- **Roles change while a screen is open:** when the owner stops being an admin, group info, the member sheet,
  Group permissions, the requests screen and the invite link screen drop what they no longer allow at once; an open
  dialog for a dropped action closes with "You're no longer an admin of this group."
- **Two taps** on any action while its first request is on its way send nothing new.
- **A member with both a number and a privacy id** is one row, under the id the core uses.
- **Large groups:** group info's member list, member search and the mention popup stay smooth at 1,024 members
  (AC-25 checks it).
- **A group name with emoji or right-to-left text** shows as typed and counts as "Editing" says.
- **Removing the last other member** is allowed; the group then has only the owner.
- **The owner removed by another admin** while in any of these screens: the screen becomes the left group's (group
  info) or closes (the others) with "You're no longer a member of this group."
- **Signed out (unlinked):** these screens close with the rest of the app, as spec 007 says.
- **Logs:** each action logs its kind and outcome only: no group name, description, member id, name, number, link,
  invite code or mention (PRD F-SEC-8). Names, photos and links never go into fixtures or screenshots; tests use
  DESIGN §12 sample data.

## Alternatives considered

- **Show every action, disabled** for a non-admin: tells them what exists, but WhatsApp hides them (intent question
  10).
- **Keep "Approve new members" and send requests to the phone:** no fork work, but a switch that turns on a list
  ZapFast cannot show (intent question 4).
- **Read edit and leave results from the core's error text:** no fork work, but the words would be the core's
  English and a success could not be told from a missed answer (spec question 1).
- **WhatsApp's invite card** for people who could not be added: the core cannot send that message kind; a text with
  the link lets them join (spec question 4).
- **A QR code for the link:** the design names it; sharing the link covers the need, and a QR screen can come later
  (spec question 3).
- **Set the timer and every permission right after the group is made,** as the intent first said: no change to
  the core's create command, but up to five more requests, each of which can fail on its own and each may be
  announced to the group as a change; the library's create request takes the timer and three of them (spec question
  6).
- **The link card on Group permissions,** as DESIGN GroupPerms draws: one screen fewer, but a member allowed to
  share the link could not reach it, since Group permissions is for admins.
- **About on member rows,** as DESIGN GroupInfo draws: one request per member on every open; spec 036 left About
  off its lists for the same reason (spec question 2).

## Risks and limits

- **Every change here is seen by other people.** A new group appears on its members' phones; adding, removing and
  promoting people show as a system message to the whole group, and leaving is shown to its admins; a rename or new
  photo changes the group for everyone; a reset link stops working for everyone. Limited by the confirmations listed
  and by hands-on runs only in the test group (intent question 13).
- **Sending the invite link** reaches the refused people's own chats; it goes only on Send, to the people ticked.
- **The invite link is a secret:** anyone with it can join. ZapFast holds it only as "The invite link" says; the
  share text and the invite messages are the owner's to send. The hands-on run ends with Reset link.
- **The two settings set after creating can fail:** the group then exists with WhatsApp's default for what failed,
  and the snackbar names it. If ZapFast is stopped before they go out, the group keeps WhatsApp's defaults for them
  with no snackbar; group info shows the settings as they are.
- **Join requests through the fork:** the library's request list and answers are new to the core; the plan checks
  them in the fork's tests. Requests cannot be tried hands-on without someone asking to join the test group; the
  hands-on run does it only if the owner names a second number for that run (AC-28).
- **A group made with no answer in time** may exist; the words tell the owner to check before trying again.
- **Group size:** the fake core's sample includes a group of 1,024 members (AC-25).
- **The invite for people WhatsApp won't add** is never tried hands-on: the test contact can be added, and the run
  sends nothing to anyone else. It is checked on the fake core only, and build.md lists it as not checked.
- **One fork pull request** carries all the fork work; slices B, C and D wait for it (see "Slices").

## Acceptance criteria

| ID | When | Then | Checked by |
|---|---|---|---|
| AC-1 (A) | Tap a group's header; a 1:1's; a left group's | Group info for the group and the left group (read-only); contact info for the 1:1 as spec 036 | UI test |
| AC-2 (A, C) | Group info as an admin, a member when only admins edit, a member when members edit, the creator, a left group; with and without photo, description and created date | Rows shown and hidden as "Group info" and "A left group" say; "Only admins can edit this group's info"; "Created by …" in each form; "Add group description" only when allowed; a long description shows "more" and expands; Pending requests left out while not connected | Screenshot tests light and dark, 200 % text, right to left; view model test |
| AC-3 (A) | Members: 1, 5, 11 and 1,024 members; admins, the creator, saved and unsaved, privacy id only, one member with both a number and a privacy id; search | Count words; order You, admins, rest; Admin chips; second lines as listed; one row for the member with both; search button only above 10; search matches; empty words | View model test; screenshot test |
| AC-4 (A, C) | Tap each kind of member row as an admin and as a member; the owner's row; the creator's | Sheet rows as listed; nothing for the owner's row; no admin rows for the creator | UI test |
| AC-5 (C) | Make admin, dismiss, remove, remove the last other member; each failure kind; two taps; the owner demoted meanwhile | Snackbars; remove dialog words; each failure's words; one request; rows drop with "You're no longer an admin of this group." | View model tests on the fake core |
| AC-6 (A) | Exit group; Exit and delete (both work, the delete fails); Delete group on a left group; not connected; failure | Dialog words; left state and the left-group line; back to the list; left kept with item 17's words; delete dialog; failure words | View model tests on the fake core; UI test |
| AC-7 (B) | Edit name and description: blank name, 100 and 101 characters, emoji and right-to-left names, 2,048 description, remove description, change both and one fails, refused, not connected, discard, another admin changes a touched field | Limits held, counted in code points; only changed parts sent; per-field failure words; refusal words; discard dialog; the owner's value saved | View model tests on the fake core |
| AC-8 (B, D) | Photo: take, choose, crop, remove; each fails; refused; a photo with location details | Item 13's camera and picker; item 13's crop editor locked square; sent on Done as a JPEG of at most 640 pixels with no location or camera details; loading then the photo; failure and refusal words | UI test; view model test on the fake core |
| AC-9 (C) | Add members: pick two; all added; one refused for each reason; the group full; not connected | Current members ticked and greyed; snackbars; the dialog's sections; Invite via link only when the link may be shared | View model tests on the fake core |
| AC-10 (C) | Group permissions: each switch on and off, works and fails; Approve off with 3 waiting; as a member | Switch moves, then stays or moves back with words; the approval dialog without a count; screen not offered to a member | View model tests on the fake core |
| AC-11 (C) | Invite link: open, copy, share, reset; failures; not connected; refused; as a member allowed and not | Link shown, never logged; the clip marked sensitive; "Link copied" below Android 13; share text; reset dialog and "Link reset"; failure words; row shown only when allowed | View model tests on the fake core; log test |
| AC-12 (C) | Invite people refused for privacy: untick one, Send; one send fails; the link loading and failing; a person with only a privacy id | One text message each in their chats, made if missing; nothing before Send; Send off until the link arrives; failure words; the privacy-id rule; counts in the snackbar | Repository test on the fake core |
| AC-13 (C) | Join requests: 0, 1, 3; approve, reject; another admin answers; a request already answered; requests change while open; not connected | Row and count; list order and times; snackbars; rows go; "This request was already answered"; reread on change; no notification | View model tests on the fake core; Rust unit tests of the fork commands |
| AC-14 (D) | New group step one: pick, unpick, chips, search, a typed number on and not on WhatsApp, back and forth between steps | Subtitle counts; chips removable; Next only with one picked; number row as spec 036's words; picks kept | View model test; screenshot tests |
| AC-15 (D) | Step two: no name, 100 characters, photo picked and unpicked, timer chosen, permissions changed, discard | Create enabled only with a name; discard dialog | View model test; screenshot tests light and dark |
| AC-16 (D) | Create: made; made with a timer, Invite via link on and Send messages off, the last fails; only the photo fails; made with some not added; each `CreateFailure`; no answer then a late group, with the screen open and closed; two taps | Conversation opens; the timer and three switches in the create request, the other two sent after; snackbar names the failed one, or "Group photo"; the refused dialog; failure words; goes on as Made with the follow-up settings while open, appears in the list once closed; one request | View model tests on the fake core |
| AC-17 (D) | The FAB menu and New chat | New group second in the menu after New chat; New group row above New contact | UI test; screenshot test |
| AC-18 (E) | Mentions: "@" at the start, after a space, inside a word; type letters, accents, digits; Everyone in a group of 32 and 33 as admin and not; pick; backspace; type inside; paste; back; a 1:1 | Popup opens only where listed; filters; Everyone rule; "@{name} " in `primary`; one-unit backspace; plain text after typing inside; pasted text plain; back closes the popup only; no popup in a 1:1 | UI tests; view model test |
| AC-19 (E) | Send and edit a message with two mentions and "@all"; remove one when editing | The core gets the mentioned ids and a text with "@" and each id; the bubble shows names; the edit field shows names and sends the rest | Repository tests on the fake core; Rust unit test in `zapfast-ffi` |
| AC-20 (all) | Live: a rename, photo, description, member joins, leaves, is promoted, a permission change, the owner removed, while each screen is open | Screens update in place; untouched edit fields take new values; the owner-removed rules | View model tests on the fake core |
| AC-21 (all) | Rotation and TalkBack on each new screen and the popup | Kept state as listed; every listed label read; the popup's announcement | UI test; TalkBack check on the phone |
| AC-22 (all) | The bridge on sample data | Every new command reaches the core; each event maps; `Debug` printing shows no group name, description, id, number, link, code or mention | Rust unit tests in `zapfast-ffi` |
| AC-23 (A to D) | The fork change | Created time kept; the share-link permission sets WhatsApp's member link mode; requests listed, answered and "changed" on each request notification; typed edit and leave answers; the core's own tests pass | Rust unit tests in the fork |
| AC-24 (all) | Logs during each action | No group name, description, id, name, number, link, invite code or mention | Unit tests of `toString`s; logcat on the phone |
| AC-25 (A, E) | 1,024 members: open group info, search, open the popup and type | Member search and popup filtering finish within the plan's limit over 1,024 sample members; scrolling and typing look smooth on the phone | View model test; hands-on look on the phone |
| AC-26 (all) | A screen open when the account is unlinked | It closes with the rest of the app | UI test |
| AC-27 (all) | Screens against `docs/design/screens/` | GroupInfo, GroupPerms, NewGroupMembers, NewGroupDetails, ConvGroup and ComposerReply match apart from the deviations under "Concerns", listed in build.md; the screens under "Screens with no design of their own" have no image and are reviewed by the owner | Screenshot tests (`verifyRoborazziDebug`) |
| AC-28 (all) | Hands-on on the owner's phone (intent question 13) | The test group with only the test contact: made with a photo, timer and permissions; edit name, description and photo; each permission; make, dismiss, remove and add back the test contact; link copy, share to "You" and reset (the run ends with the link reset); mention and "@all"; Exit group as the only admin (WhatsApp picks a new admin; only admins are told); then Exit and delete; join requests only if the owner names a second number for that run; each shows on the primary phone | Rows added to `docs/system-review/checklists/05-chat-info-groups-and-contacts.md` |

## Concerns

- **DESIGN GroupInfo** draws Voice and Video (item 31), shows About on member rows (this spec shows the number for
  people not saved, spec question 2), draws the hero with no photo and has no Media, Starred, Notifications, Pending
  requests or Exit rows, which this spec adds from PRD §11.4 and F-GRP-2 and F-GRP-4. **DESIGN GroupPerms** labels
  the switch "Invite via link or QR" (no QR, spec question 3) and puts the link card on the same screen (here it is
  its own screen, reached from group info, so a member allowed to share sees it). **DESIGN NewGroupDetails** has no
  photo sheet; **DESIGN ComposerReply** shows the popup with 3 rows (this spec allows 4 visible). The plan proposes
  the matching DESIGN §11 edits; the owner decides, as product documents change only on the owner's word.
- **Core commands checked** (evidence, nothing to decide) against the fork's `android-core` branch at f3e6f0b:
  `CreateGroup` (name, members and photo; it builds WhatsApp's create request with the library's defaults),
  `GroupInviteLink`, `AddGroupMembers`, `SetGroupPermission` with `EditInfo`, `SendMessages`, `AddMembers` and
  `ApproveMembers`, `ChangeGroupMember` (promote, demote, remove), `SetGroupName`, `SetGroupDescription`,
  `SetGroupPicture`, `SetDisappearingTimer` (groups too), `LeaveGroup`, `DeleteChat`, `SendText` and `EditText` with
  mentions; the events `GroupCreated`, `GroupInviteLink`, `GroupMembersAdded`, `GroupPermissionSaved`,
  `GroupMemberChanged`, `GroupSaving`. Edit and leave answers today are an `Error` text and `GroupSaving` (spec
  question 1). The group name limit is 100 and the description's 2,048, from the library.
- **The WhatsApp library** under the core (whatsapp-rust at 719f294) has `set_member_link_mode`,
  `get_membership_requests` (each with the time it was asked), `approve_membership_requests`,
  `reject_membership_requests`, and the group metadata's `creation_time` and creator; its group notifications include
  new, revoked and asked join requests; and its create request (`GroupCreateOptions`) takes the member link mode,
  member add mode, approval mode and disappearing time. The core uses none of these yet; they are the fork change.
  The library's own size constant (257, an A/B setting) is not WhatsApp's real limit, so this spec names none.
- **Item 15's invite sheet** is unchanged; **item 17's** screens are unchanged; **item 13's** crop editor gains a
  square-locked mode, which item 13's part 2 must allow for (the build session decides with the owner); **item 21's**
  FAB menu and New chat gain New group, and its contact list, number check and Media, links and docs are reused;
  **item 23** adds group info's Disappearing and Lock chat rows and reuses New group's timer choices; **item 11's**
  edit carries mentions; **step 3a** owns the conversation's top bar and composer, where the header tap and the popup
  go; **step 3b** owns the transitions. None of their documents is edited here.
- **The leave notice** (owner, 2026-12-24): the intent said leaving is announced to the group; this spec follows
  WhatsApp's current behaviour (admins only), recorded under "Decisions taken from the intent".
- **Fork order** (2026-12-22): item 21's fork pull request (About and the save result) goes first; this item's is
  cut from the fork after it. Item 23's fork change (its default timer and privacy setting) touches the same command
  and event lists and the worker; build order puts item 22 first, so item 23 rebases on this one. Items 13 to 20 plan
  their own fork pull requests in the same files; whichever merges later rebases. The build session decides the
  order with the owner.

## Questions for the owner

1. **Typed answers for edits and leaving.** The core reports a failed rename, description, photo or leave only as an
   English error text. Add typed answers for these to the same fork pull request, so ZapFast shows its own words and
   can tell a failure from a missed answer? Recommendation: yes; the fork pull request is made anyway.
   **Answer (owner, 2026-12-24):** yes.
2. **Member rows.** Show the number under members who are not saved contacts, and nothing under saved ones, instead
   of each member's About (one request per member)? Recommendation: yes, as spec 036 did for New chat.
   **Answer (owner, 2026-12-24):** yes.
3. **QR code.** Leave out the design's QR code and keep "Invite via link" with Copy, Share and Reset?
   Recommendation: yes; a QR screen can be a later item.
   **Answer (owner, 2026-12-24):** yes.
4. **The invite for people who can't be added.** WhatsApp sends them a special invite card, which the core cannot
   send. Send the link as an ordinary text message in each person's chat instead, only when you tap Send?
   Recommendation: yes.
   **Answer (owner, 2026-12-24):** yes.
5. **New join requests.** Show the count in group info only, with no notification for a new request (notifications
   are item 16's)? Recommendation: yes.
   **Answer (owner, 2026-12-24):** yes.
6. **Settings in the create request.** The intent said the timer and permissions are set right after the group is
   made. The WhatsApp library can send the timer and three of the switches (Add other members, Invite via link,
   Approve new members) inside the create request, which the fork would pass; only Edit group settings and Send
   messages would still be set after. Do that? Recommendation: yes; fewer requests, fewer "changed the settings"
   notices in the new group, and less that can fail.
   **Answer (owner, 2026-12-24):** yes.
7. **EGM review.** Run the EGM review on this spec before you accept it (installed for this session only)?
   Recommendation: run it, since everything here is seen by the group's members.
   **Answer (owner, 2026-12-24):** yes.

## Revisions

- 2026-12-22: first draft.
- 2026-12-24: the owner's answers recorded (yes to all seven).
- 2026-12-24: EGM review fixes applied; Copy group name, Approve all, the Exit group action on item 17's
  snackbar and New group's permission summary words cut (owner).
