# Intent: contacts, new chat and contact info

**Status:** Accepted (owner, 2026-12-22)
**Triage:** [TR-063](../../triage.md) · **Raised by:** Owner · **Written:** 2026-12-22 by Claude, with the owner
**From:** [PRD §9.19](../../../PRD.md#919-contacts-con) F-CON-1 to F-CON-4;
[PRD §9.2](../../../PRD.md#92-chat-list-chl) F-CHL-8 (the FAB menu, moved here from item 17);
[PRD §9.6](../../../PRD.md#96-media-photos-videos-documents-med) F-MED-9 (Chat info's "Media, links & docs");
[PRD §11.4](../../../PRD.md#114-chat-info-contact-or-group), [§8](../../../PRD.md#8-information-architecture-and-navigation);
DESIGN §11 "ChatsFab", "NewChat", "NewContact", "ContactInfo", "MediaDocs", `screens/ChatsFab-*.png`,
`screens/NewChat-*.png`, `screens/NewContact-*.png`, `screens/ContactInfo-*.png`, `screens/MediaDocs-*.png`
**Build order:** 21

<!-- Status becomes: Accepted (owner, YYYY-MM-DD) | Rejected (owner, date): reason | Superseded by change NNN.
     Why and for whom. No solution design, no file names. -->

## Problem

ZapFast can only open chats that already exist. There is no new-chat button, no contact list, no way to save a
number as a contact, and no Chat info: tapping the conversation's header or a mention does nothing (the owner's
choice for item 9, until this item). So the owner cannot start a chat with someone they have never messaged,
cannot check who a number belongs to, see a contact's details or the photos, links and documents a chat holds,
or block someone, without picking up the primary phone. Clear chat and Delete chat exist only on the chat list
(item 17, not built yet), and item 17 handed the FAB menu and "Join via invite link" to this item.

The core already does most of the WhatsApp side. It knows every contact's saved name and profile name and sends
them to the app (the list crosses the bridge today, for names). It can check a number, save it as a contact with
a first and full name, and optionally add it to the phone's address book; open a chat for a number; block and
unblock; fetch a profile picture in a small or full size; list a chat's pictures, videos, documents and links; and
mute, clear and delete a chat. Of these only the contact names and the blocked list reach the app; item 15 adds the
number check and opening a chat by number, and item 17 adds mute, clear and delete. A group's member list already
crosses the bridge, which is all "groups in common" needs. Two things the core does not do: fetch another person's
About text (it reads only the owner's own), and read the phone's own contacts, which the PRD does not ask for in v1.

The PRD's words:

> **F-CON-1** (P0): The contact list comes from WhatsApp (core contacts/address-book names), with address-book
> names taking priority as on desktop. A person's name, in this order: the name saved in the phone's address book;
> else their WhatsApp profile name with a `~` before it (`~Ada`); else the chat's own name, unless it is only
> digits; else their number, formatted; else `Unknown`. Our own account reads `You` […]. Reading the device
> contacts is **not required** in v1.
>
> **F-CON-2** (P0): New contact: enter a number with its country code and a name; the core checks whether it's on
> WhatsApp (core `NewContact`, `SaveContact`).
>
> **F-CON-3** (P0): Contact info: photo (opens a full view in a cookie shape), about, phone, shared media, groups
> in common, block, mute, disappearing, export, lock.
>
> **F-CON-4** (P1): Contact pickers (New chat, New group, New call) have an A–Z fast scroller.
>
> **F-CHL-8** (P0): Expressive FAB menu (FloatingActionButtonMenu): New chat, New group, New contact, Join via
> invite link.
>
> **F-MED-9** (P1): Chat info → "Media, links & docs" grid/list (core `LoadChatMedia`).

The names rule of F-CON-1 is already built (item 9); what is missing is the list itself.

## Proposed outcome

- **New-chat button.** The chat list has the expressive FAB; it opens the FAB menu with New chat, New contact and
  Join via invite link (New group joins it with item 22).
- **New chat.** A screen listing the owner's contacts on WhatsApp, A to Z with a fast scroller, with search by name
  or number. A tap opens the chat (a new, empty one if they never talked). At the top: New contact and Join via
  invite link. Typing a full number that is not a contact offers to message it, checked first, saving nothing.
- **New contact.** Enter a name and a number with its country code; ZapFast says whether the number is on WhatsApp
  before anything is saved, then saves the contact (and, if the owner wants, to the phone's address book) and
  opens the chat. The same form edits a saved contact's name from contact info.
- **Contact info.** Tapping a 1:1 conversation's header, or a mention, opens it: the photo (tap for the full view
  in a cookie shape), name, number and About; Message and Search; "Media, links and docs" with a strip of recent
  items; Starred messages; groups in common, each opening its group; notifications (mute); Block or Unblock; Clear
  chat and Delete chat, each with confirmation.
- **Media, links and docs.** The full screen behind that row: Media, Links and Docs tabs, by month, each item
  opening where it belongs (the viewer, the browser, the file).
- **Join via invite link.** Paste a link; item 15's group preview opens, with Join group.

The owner would notice it the first time they message a new number from ZapFast without touching the phone.

## Affected users and systems

- **Users:** the owner, on the OnePlus Nord CE 4 and the Moto, starting chats and looking people up.
- **Modules:** [05 Chat info, groups and contacts](../../system-review/05-chat-info-groups-and-contacts.md) (all
  the new screens), [02 Chat list and organization](../../system-review/02-chat-list-and-organization.md) (the FAB
  and its menu), [03 Conversation and messaging](../../system-review/03-conversation-and-messaging.md) (the header
  and mention taps, any conversation menu entries), [04 Media](../../system-review/04-media-voice-and-expressions.md)
  (Media, links and docs opens the viewer and files), [10 Platform](../../system-review/10-platform.md) (the bridge's
  new commands and events, profile pictures, a possible fork change).
- **Outside systems:** WhatsApp's servers and the owner's phone. Saving a contact changes the real account's
  contacts and can add it to the phone's address book; blocking reaches the person's own WhatsApp (they stop
  getting messages, calls and presence); clear and delete remove messages on every linked device.

## Constraints

- **Documents now, build later** (owner, 2026-12-22): only the intent, spec and plan are written now. The plan's
  part 1 (bridge, data and core work, no screens) is written after the spec; part 2 (the screens) after the
  overhaul steps it touches. The build waits until the Material 3 Expressive overhaul is done, chiefly step 3a
  (the conversation, TR-052, change 025, building now: its top bar is where the header tap goes) and step 3b (the
  chat list and shell, TR-053, change 026: the FAB sits on its screen, and New chat and contact info use its top
  bars and transitions). It is built in the owner's own Claude Code session.
- **Work it meets** (checked 2026-12-22 on `main` and the open pull requests):
  - **Item 15** (TR-057, plan part 1 agreed) adds the number check, opening a chat by number and the invite
    preview and join. Item 21 reuses all three and adds no second check.
  - **Item 17** (TR-059, plan part 1 agreed) adds mute, clear and delete with their confirmations, and handed this
    item the FAB menu and Join via invite link; contact info reuses its commands and dialogs.
  - **Item 18** (TR-060, plan part 1 agreed) owns in-chat search and the per-chat Starred screen, which contact
    info's Search and Starred open, and lists contacts without a chat in search results from the same contact list.
    The list and its sorting are shared: whichever is built first adds them.
  - **Item 16** (TR-058, plan part 1 agreed) reads a chat's mute, which contact info changes.
  - **Item 13** (TR-055) and **item 14** (TR-056): what they send and play shows up in Media, links and docs; no
    shared code beyond item 12's viewer.
  - **Item 11** (TR-049, change 022, open PRs 69 and 74): no screen or command in common found; message info and
    forward read names by the same F-CON-1 rule.
  - **Item 20** (contact cards, written in parallel): F-CNV-16's "Add contact" on a received contact card would open
    this item's New contact form, filled in. **Item 19** (written in parallel): nothing in common.
  - **Item 22** (groups) adds New group to the menu and New chat, Group info, and the header tap in a group; it
    reuses Media, links and docs. **Item 23** adds Disappearing, Lock chat and the Blocked list in Settings.
    **Item 25** adds the voice and video buttons and the New call picker (F-CON-4's third picker). **Item 27** adds
    Export chat. Each leaves a place in contact info, and this item adds no dead entries for them.
- **The real account.** Saving or editing a contact, blocking, clearing and deleting are real and reach the phone or
  the other person. Hands-on runs use only the chats and numbers the owner names for that run (CLAUDE.md "Safety");
  never block, clear or delete a real person's chat unless the owner asks in that run. CI and screenshot tests use
  `FakeCoreBridge` and DESIGN §12 sample data only.
- **No new permission:** the phone's contacts are not read (F-CON-1); saving to the phone's address book goes
  through WhatsApp's contact sync, not through Android's contacts.
- **What must not change:** the F-CON-1 name order as item 9 built it; the chat list's order and rows as items 7 and
  17 and the overhaul leave them; the layering rules (TRD §6.2).
- Bundle any fork change into one fork pull request and move the core once. One may be needed, for a contact's
  About (question 1); everything else is in the core's `core` feature today, which the spec confirms command by
  command.
- Names, numbers, About texts and photos never go into logs, fixtures, screenshots or commits (PRD F-SEC-8).

## Open questions

For the owner, in one message. Each has a recommendation.

1. **A contact's About.** F-CON-3 lists About, but the core fetches only the owner's own, and ZapFast desktop shows
   none for other people. Add a small fork change so contact info shows it, or leave About out?
   Recommendation: add it, as this item's one fork change; the spec checks that WhatsApp answers for other people
   and what it shows when their privacy hides it. The New chat rows show the number instead of About, so the list
   needs no About for every contact.
   **Answer (owner, 2026-12-22):** yes, make the fork change.
2. **Profile pictures.** Nothing fetches photos yet; every avatar is initials. Contact info needs the photo and its
   full view. Bring photos across the bridge in this item and show them everywhere a person or group avatar is
   drawn (chat list, conversation header, New chat, contact info), with initials while loading or when there is
   none? Or only on this item's screens? Recommendation: everywhere, so a person does not have a photo in one place
   and initials in another; the overhaul's screens are done by then.
   **Answer (owner, 2026-12-22):** yes.
3. **What contact info has now.** Recommendation: photo, name, number, About; Message and Search; Media, links and
   docs; Starred messages; groups in common; Notifications (mute: 8 hours, 1 week, Always, as item 17); Block or
   Unblock; Clear chat; Delete chat; an edit button for the saved name. Left for their items, not shown until then:
   voice and video (25), Disappearing and Lock chat (23), Export chat (27).
   **Answer (owner, 2026-12-22):** yes.
4. **Media, links and docs (F-MED-9).** No item owns it yet. Build the full screen here, with group info (item 22)
   reusing it? Recommendation: yes.
   **Answer (owner, 2026-12-22):** yes.
5. **Who the contact list shows.** The core knows many people only by profile name (from groups). List only the
   owner's saved contacts, as WhatsApp's New chat does, with search also finding a full number to message?
   Recommendation: saved contacts only, plus "Message +91 …" for a typed number that is on WhatsApp (item 15's
   check, nothing saved).
   **Answer (owner, 2026-12-22):** yes.
6. **Saving to the phone.** The core can also add a new contact to the phone's address book through WhatsApp's
   contact sync. Offer a "Save to phone" switch on New contact, on by default as WhatsApp has it? Recommendation:
   yes, on by default.
   **Answer (owner, 2026-12-22):** yes.
7. **Editing and deleting a contact.** The core can rename a saved contact but has no command to delete one.
   Offer rename from contact info's edit button (the New contact form, filled in), and leave deleting a contact to
   the phone? Recommendation: yes.
   **Answer (owner, 2026-12-22):** yes.
8. **FAB menu and New chat's top entries.** Show New chat, New contact and Join via invite link now, and add New
   group with item 22 (no dead entries, as for item 17)? Recommendation: yes.
   **Answer (owner, 2026-12-22):** yes.
9. **Header taps in groups.** Contact info is for 1:1 chats; group info is item 22. Keep a group's header and a
   group's own name not tappable until item 22, while a mention in a group opens that person's contact info?
   Recommendation: yes.
   **Answer (owner, 2026-12-22):** yes.
10. **Hands-on runs.** Which chats and numbers may the run use? Recommendation: contact info, media and groups in
    common on the test contact chat named for the run; New chat and "Message a number" on the owner's own number
    ("You"); save and rename a contact only for a number you name for the run, then put the name back; block and
    unblock only on a number you name for the run, unblocked again at the end; clear and delete only on a test chat
    you make for the run.
    **Answer (owner, 2026-12-22):** yes.

## Revisions

- 2026-12-22: the owner's answers recorded under each question (yes to every recommendation, the fork change for
  About included); the owner answered a short summary of the ten questions in the chat.
- 2026-12-22: accepted by the owner.
