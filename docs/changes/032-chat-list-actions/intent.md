# Intent: chat-list actions and organization

**Status:** Accepted (owner, 2026-12-22)
**Triage:** [TR-059](../../triage.md) · **Raised by:** Owner · **Written:** 2026-12-22 by Claude, with the owner
**From:** [PRD §9.2](../../../PRD.md#92-chat-list-chl) F-CHL-3, F-CHL-5 to F-CHL-8, F-CHL-10, F-CHL-11;
[PRD §9.11](../../../PRD.md#911-organization-search-starred-pinned-labels-archive-org) F-ORG-3 to F-ORG-6;
[PRD §8](../../../PRD.md#8-information-architecture-and-navigation), [§11.2](../../../PRD.md#112-chats);
DESIGN §11 "Chats", "ChatsSelect", "ChatsFab", "Archived", "Labels", "ChatsEmpty" (the empty filter result),
`screens/ChatsSelect-*.png`, `screens/ChatsFab-*.png`, `screens/Archived-*.png`, `screens/Labels-*.png`
**Build order:** 17

<!-- Status becomes: Accepted (owner, YYYY-MM-DD) | Rejected (owner, date): reason | Superseded by change NNN.
     Why and for whom. No solution design, no file names. -->

## Problem

The chat list can be read but not changed. A long press or a swipe on a row does nothing, so a chat cannot be
pinned, muted, archived, marked read or unread, made a favorite, labelled, cleared or deleted from ZapFast; that
still has to happen on the primary phone. There is no filter row (All, Unread, Favorites, Groups, labels), no
Archived row or screen, so archived chats cannot be seen at all, and no new-chat button. Pinned and muted chats
made on the phone already show their icons, because the list reads those fields.

The core already does the WhatsApp side of every action, and each one syncs with the phone: pin and unpin (with
WhatsApp's pin limit, which it reports), mute until a time or always, archive and unarchive, mark read and unread,
favorite, create, rename, recolour and delete labels and set a chat's labels, clear a chat and delete a chat (both
only once the phone agrees), and whether archived chats stay archived when a new message arrives (the phone's own
setting wins). None of these cross the bridge yet, except mark read and drafts. The bridge also leaves archived
chats out of the list, and a chat carries no favorite, label or archived field to the app.

The PRD's words:

> **F-CHL-3** (P0): Filters as an M3E connected ButtonGroup/ToggleButton row: All · Unread · Favorites · Groups,
> then the user's labels.
>
> **F-CHL-5** (P0): Long-press selects rows and shows a HorizontalFloatingToolbar with Pin, Mute, Archive, Mark
> read/unread, Lock and Delete; Favorite and Labels are in the top bar's overflow menu.
>
> **F-CHL-6** (P1): Swipe actions: swipe right to archive, swipe left to mark read/unread, with spring-back and
> haptic feedback at the threshold.
>
> **F-CHL-7** (P0): "Archived" and "Locked" entry rows appear at the top when non-empty. Locked opens only after
> authentication (F-SEC-3).
>
> **F-CHL-8** (P0): Expressive FAB menu (FloatingActionButtonMenu): New chat, New group, New contact, Join via
> invite link.
>
> **F-CHL-10** (P1): Drafts appear as "Draft: …" in the preview (core `SaveDraft`).
>
> **F-CHL-11** (P1): Mute options: 8 hours, 1 week, Always. Muting syncs to the phone (core).
>
> **F-ORG-3** (P0): Labels: create, rename, recolor, delete; assign to chats; filter by label (core label
> commands).
>
> **F-ORG-4** (P0): Archive and unarchive; the "Keep chats archived" behavior follows the core setting.
>
> **F-ORG-5** (P0): Favorites: mark chats as favorites; Favorites filter.
>
> **F-ORG-6** (P1): Clear chat, Delete chat (with confirmation).

F-CHL-10 is mostly done: change 018 shows "Draft: …" in a row. What is left is the desktop's rule that a chat
with a draft stays in the list even if no message was ever exchanged, which the bridge left out for this item.

## Proposed outcome

- **Selecting chats.** A long press on a row selects it; more taps add or remove rows; the top bar shows the count,
  Select all and an overflow menu; the floating toolbar offers Pin or Unpin, Mute or Unmute (8 hours, 1 week,
  Always), Archive, Mark read or unread, and Delete. The overflow holds Favorite and Labels. Back or the close
  button leaves selection. Each action applies to every selected chat and shows on the phone too.
- **Swiping.** A row swiped right is archived, swiped left is marked read or unread, with a haptic at the
  threshold and spring-back, and a short message with Undo after an archive.
- **Filters.** Under the search bar, a row of toggle buttons: All, Unread (with its count), Favorites, Groups, then
  each label. An empty result says so and offers to show all chats.
- **Archived.** An "Archived" row at the top of the list when any chat is archived opens the Archived screen, which
  lists them with the same row actions (Unarchive in place of Archive) and says whether new messages bring a chat
  back out.
- **Labels.** The owner can create, rename, recolour and delete labels and put labels on chats; each label becomes a
  filter.
- **Clear and delete.** Clearing a chat's messages or deleting a chat asks for confirmation first, and the row
  changes only once the phone has agreed, with a message if it refused.
- **FAB menu.** The new-chat button opens the expressive FAB menu with the entries the app can act on.
- **Drafts.** A chat with a draft stays in the list.

The owner would notice it the first time they archive a noisy group with one swipe and it is archived on their
phone too.

## Affected users and systems

- **Users:** the owner, on the OnePlus Nord CE 4 and the Moto, tidying their chat list.
- **Modules:** [02 Chat list and organization](../../system-review/02-chat-list-and-organization.md) (the actions,
  filters, Archived, labels, the FAB menu), [10 Platform](../../system-review/10-platform.md) (the bridge's new
  commands, events and chat fields), [08 Notifications](../../system-review/08-notifications-and-system.md) (a mute
  or an archive made here is what item 16's notifications read), [09 Settings](../../system-review/09-settings-privacy-and-security.md)
  (the "Keep chats archived" switch and the Labels row are item 28's Settings screens).
- **Outside systems:** WhatsApp's servers and the owner's phone. Every action here changes the real account and
  shows on the phone; clear and delete remove messages for good on every linked device.

## Constraints

- **Documents now, build later** (owner, 2026-12-22): only the intent, spec and plan are written now. The build
  waits until the Material 3 Expressive overhaul is done, chiefly step 3b (the chat list and shell, TR-053, change
  026), because item 17 changes the same screen, rows and top bar; it is built in the owner's own Claude Code
  session.
- **Item 11 is not started.** The build order lists item 17 as needing items 7 (merged) and 11 (message actions,
  not started). What item 17 would take from item 11 is the floating selection toolbar (DESIGN §15 row 12 names it
  "later" for items 11, 17, 18 and 12) and the selection pattern; the actions themselves are different commands.
  The owner chose to let item 17 go without item 11 (question 1): whichever is built first adds the floating
  toolbar to the design system, and the other reuses it.
- **Work in flight it meets** (2026-12-22): step 2b (colours, PR 49) and step 3b in the owner's session; item 13
  (TR-055) adds the camera button's photo send (F-CHL-13), which sits in the same top bar; item 15 (TR-057) reads
  the chat list's order for its launcher and share shortcuts (archived chats left out) and owns the invite-link
  preview the FAB's "Join via invite link" would open; item 16 (notifications, written in parallel) reads a chat's
  mute and archive to decide what to notify, and its "Mark as read" action changes the same unread state; item 18
  (search and starred, written in parallel) owns the search bar above the filter row and the Archived screen's
  search icon. Item 17 does not edit those items' documents. Built one at a time, these are ordinary rebases.
- **Later items it leaves room for:** Lock and the Locked row (F-CHL-5, F-CHL-7) need app lock and authentication,
  item 23, which comes after this item; the FAB's New chat, New contact and New group open screens from items 21
  and 22; the "Keep chats archived" switch and the Labels row in Settings are item 28's (F-SET-13).
- **The real account.** Every hands-on action runs only in chats the owner names for that run (CLAUDE.md
  "Safety"); clear and delete only where the owner says so. CI and screenshot tests use `FakeCoreBridge` and DESIGN
  §12 sample data only.
- **What must not change:** the read-only list's rules (order, rows, subtitle, typing, drafts) as items 7 and 10 and
  the overhaul leave them; the layering rules (TRD §6.2); no new permission.
- Bundle any fork change into one fork pull request and move the core once. None is expected: every command above
  is in the core's `core` feature today; the spec confirms each one is reachable.
- Chat names, label names and message text never go into logs, fixtures, screenshots or commits (PRD F-SEC-8).

## Open questions

For the owner, in one message. Each has a recommendation.

1. **Item 11 first?** The build order puts item 11 (message actions) before this item, mainly for the floating
   selection toolbar. Item 11 is not started. Keep that order, or let item 17 go without it, with whichever item is
   built first adding the toolbar to the design system for the other to reuse? Recommendation: let item 17 go
   without item 11, so its plan does not wait on an item nobody has started.
   **Answer (owner, 2026-12-22):** yes.
2. **Lock and the Locked row.** Locking a chat needs app lock and authentication (item 23, after this item). Leave
   Lock out of the toolbar and the Locked row out of the list until item 23 adds both? Recommendation: yes; item 23
   adds them.
   **Answer (owner, 2026-12-22):** yes.
3. **FAB menu entries.** New chat and New contact (item 21) and New group (item 22) have no screens yet; Join via
   invite link can use item 15's invite preview once it is built. Show only the entries that work (at first, Join
   via invite link: paste a link, then item 15's preview), and add the rest as items 21 and 22 land?
   Recommendation: yes, no dead entries.
   **Answer (owner, 2026-12-22):** yes.
4. **"Change" on the Archived screen.** The mock's banner has a Change button for "Keep chats archived". The core
   follows the phone's own setting when the phone has sent one, which it normally has, and never sends a change
   back to the phone, so a switch in ZapFast would usually do nothing. Show the banner with the setting in effect,
   with no Change button (it is changed on the phone)? Recommendation: yes; item 28's Settings switch then gets the
   same answer.
   **Answer (owner, 2026-12-22):** yes.
5. **Where clear and delete live.** Delete is in the selection toolbar (one or more chats, with confirmation). Put
   Clear chat in the selection overflow menu, offered when one chat is selected, and leave the conversation's own
   menu and chat info to item 21? Recommendation: yes.
   **Answer (owner, 2026-12-22):** yes.
6. **The Labels screen.** Build the Labels screen (list, New label, the edit sheet) here, reached from the Labels
   sheet that assigns labels to the selected chats ("Manage labels"), with item 28 adding the Settings row that
   also opens it? Recommendation: yes.
   **Answer (owner, 2026-12-22):** yes.
7. **Hands-on chats.** Every action here changes the real account. Which chats may the hands-on run use?
   Recommendation: pin, mute, archive, mark unread, favorite and labels on "You" and the contact chat named for
   item 13, each put back afterwards, with a test label deleted at the end; clear and delete only on a test group
   you make for the run.
   **Answer (owner, 2026-12-22):** yes (the contact chat is not named here, CLAUDE.md "Test data").

## Revisions

- 2026-12-22: the owner's answers recorded under each question (yes to every recommendation); the
  item 11 constraint now records the owner's choice.
- 2026-12-22: accepted by the owner.
- 2026-12-22: correction while writing the spec: labels do not sync with the phone. The core keeps them on this
  device only (they are not WhatsApp lists), so "each one syncs with the phone" in Problem holds for every action
  but labels. Pin and mute reach the phone only while connected. The spec asks the owner about both.
- 2026-12-22 (owner, the spec's EGM review): intent question 3 revisited: the new-chat button and Join via invite
  link move to item 21, whose New chat screen holds Join via invite link. Intent question 4 revisited: the Archived
  screen shows one neutral line about the phone's "Keep chats archived" setting instead of saying which one is on,
  because the setting does not reach the app without a fork change. No fork change for this item.
