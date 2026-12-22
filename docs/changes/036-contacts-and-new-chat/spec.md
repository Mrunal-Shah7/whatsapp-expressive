# Spec: contacts, new chat and contact info

**Status:** Draft
**Triage:** [TR-063](../../triage.md) · **Intent:** [intent.md](intent.md) · **Written:** 2026-12-22
**From:** [PRD §9.19](../../../PRD.md#919-contacts-con) F-CON-1 to F-CON-4;
[PRD §9.2](../../../PRD.md#92-chat-list-chl) F-CHL-8;
[PRD §9.6](../../../PRD.md#96-media-photos-videos-documents-med) F-MED-9;
[PRD §11.4](../../../PRD.md#114-chat-info-contact-or-group), [§8](../../../PRD.md#8-information-architecture-and-navigation);
[DESIGN](../../design/DESIGN.md) [§11](../../design/DESIGN.md#11-per-screen-specifications) "ChatsFab", "NewChat",
"NewContact", "ContactInfo", "MediaDocs", §15 rows 14, 16, 23, 26 and 27 ·
[build order](../../README.md#build-order) item 21
**Modules:** [05 Chat info, groups and contacts](../../system-review/05-chat-info-groups-and-contacts.md),
[02 Chat list and organization](../../system-review/02-chat-list-and-organization.md),
[03 Conversation and messaging](../../system-review/03-conversation-and-messaging.md),
[04 Media, voice and expressions](../../system-review/04-media-voice-and-expressions.md),
[10 Platform](../../system-review/10-platform.md)
**EGM review:** not run

<!-- Status becomes: Accepted (owner, YYYY-MM-DD) | Superseded by change NNN.
     EGM review becomes the result line written by the egm-gate skill, or: skipped (role, YYYY-MM-DD): reason.
     It must be one of those two before the status is Accepted.
     Behaviour as a user or caller sees it. How to build it belongs in plan.md. -->

## Summary

The owner can start a chat from ZapFast. A new-chat button on the chat list opens a menu with New chat, New contact
and Join via invite link. New chat lists the owner's saved contacts A to Z and can message any number on WhatsApp;
New contact checks a number and saves it to WhatsApp's contacts and the phone's address book. Tapping a 1:1 chat's
header opens contact info, with the person's photo, number and About, their media, links and documents, the groups
the owner shares with them, mute, block, clear and delete. Profile photos replace initials wherever an avatar is
drawn.

## Words used here

- **From [spec 019](../019-media-receive/spec.md#words-used-here):** the owner, the core (the Rust engine ZapFast
  runs on), the fork (the owner's copy of the core), the bridge (what passes commands and events between the core and
  the Android app), the fake core (the bridge's stand-in in tests), the primary phone, this device, the viewer. **The
  local database** is the core's store of chats, messages and contacts on this device (spec 032's word).
- **From [spec 015](../015-chat-list/spec.md):** the list (the chat list), and the name rule F-CON-1 as item 9 built
  it ("a person's name"). **From [spec 032](../032-chat-list-actions/spec.md#words-used-here):** connected (the
  core's link state is Connected or Syncing), the mute dialog, the clear and delete dialogs.
- **From [spec 030](../030-share-and-links/spec.md):** the number check (WhatsApp says whether a number is on
  WhatsApp and under which number), opening a chat by number, and the invite sheet (DESIGN InvitePreview).
- **ZapFast desktop** is the core's own desktop app. Where this spec follows it, it says so.
- **Build-order items** are rows of [the build order](../../README.md#build-order): item 12 media viewer, item 15
  share and links, item 16 notifications, item 17 chat-list actions, item 18 search and starred, item 20 polls,
  locations and contact cards, item 22 groups, item 23 privacy and security, item 25 calls, item 27 export.
  **Step 3a** and **step 3b** are [change 020](../020-expressive-overhaul/spec.md)'s conversation step (TR-052,
  change 025) and chat list and shell step (TR-053, change 026).
- **A saved contact:** a person the core has an address-book name for (its "full name"), which WhatsApp's contact
  sync brings from the primary phone. Someone known only by their WhatsApp profile name is not a saved contact.
- **A person's chat:** the 1:1 chat with that person, listed or not, archived or not, or not made yet.
- **The test contact chat:** the 1:1 chat the owner names for a hands-on run. Its name and number never go into
  the repository.
- **Spec question N** is a question in this spec's "Questions for the owner"; **intent question N** is one in
  [the intent](intent.md).

## Decisions taken from the intent

- A contact's About is shown, through one small fork change (intent question 1).
- Profile photos come across the bridge in this item and show everywhere an avatar is drawn, with initials while
  loading or when there is none (intent question 2).
- Contact info has the rows listed under "Contact info"; voice and video (item 25), Disappearing and Lock chat
  (item 23) and Export chat (item 27) are added by their items and not shown before (intent question 3).
- Media, links and docs is built here as a whole screen; group info (item 22) reuses it (intent question 4).
- New chat lists saved contacts only, plus "Message" for a typed number on WhatsApp, saving nothing (intent
  question 5).
- New contact has a "Sync to phone" switch, on by default (intent question 6).
- A saved contact is renamed from contact info's edit button; deleting a contact stays on the phone (intent
  question 7).
- The menu and New chat's top rows are New chat, New contact and Join via invite link; New group comes with item 22
  (intent question 8).
- A group's header and a group's own name are not tappable until item 22; a mention in a group opens that person's
  contact info (intent question 9).
- Hands-on runs use the chats and numbers listed under AC-25 (intent question 10).

## Parts

The plan may build these one after another; each works without the next.

1. **Photos:** profile photos across the bridge and in every avatar; the full view.
2. **New chat and New contact:** the new-chat button and its menu, New chat, Message a number, New contact and
   Edit contact, Join via invite link.
3. **Contact info:** the header and mention taps, contact info with About, block, mute, clear and delete, groups
   in common, and the blocked conversation (spec question 1).
4. **Media, links and docs:** the full screen and contact info's row and strip.

## What will change

### Profile photos (part 1)

- **Where:** every avatar ZapFast draws for a person or a group shows that person's or group's profile photo: chat
  list rows, the conversation's top bar, sender avatars in a group conversation, New chat rows, contact info's hero,
  groups in common, and any screen built before this item that draws an avatar (item 15's share sheet, item 18's
  search results, item 17's selection, item 11's message info and forward list). The own-avatar chip in the search
  bar (DESIGN Chats) shows the owner's own photo.
- **Initials:** an avatar shows the initials and colour it shows today until its photo is known, and keeps them
  when the person or group has no photo, hides it from the owner, or the photo could not be fetched. A photo that
  arrives fades in over 150 ms (no fade under reduced motion); it never changes the avatar's size or shape.
- **When photos are fetched:** a small photo is asked for when its avatar is first drawn, not for every chat at
  start. The core keeps a photo for 24 hours and shows the last one it has at once while it asks again, as ZapFast
  desktop does; while not connected, it asks once connected. ZapFast asks for each person or group at most once per
  screen visit.
- **The full view:** tapping contact info's hero photo opens the full-size photo on a dark backdrop, clipped to the
  Cookie9 shape (F-CON-3), with the person's name above it and a back button; system back and a downward swipe
  close it. The small photo shows, enlarged, until the full one arrives. With no photo the hero is not tappable.
  Under reduced motion the view opens without the shared-element movement.
- **No new permission, no new setting.** Photos are kept by the core on this device as it keeps them for ZapFast
  desktop, and go with the account's data on unlink.

### The new-chat button and its menu (part 2)

- **The button** (DESIGN Chats, ChatsFab; §15 row 16): a Medium expressive FAB (`add_comment`, spoken "New chat") at
  the bottom end of the chat list, above the floating nav bar. It shows only on the Chats tab, and hides in item
  17's selection mode and item 18's expanded search.
- **The menu:** a tap opens the FAB menu over a `surface` scrim at 82 %, right-aligned (left in right to left):
  **Join via invite link** (`link`), **New contact** (`person_add`), **New chat** (`chat`), as 56 dp
  `primaryContainer` pills, with the button turned into a 64 dp `primary` close button (`close`, spoken "Close
  menu"). New group joins with item 22 (intent question 8). A tap on an item opens its screen and closes the menu;
  close, system back and a tap on the scrim close it. TalkBack reads it as a menu of three items.

### New chat (part 2)

- **Top bar** (DESIGN NewChat): back, the title "New chat" with the subtitle "214 contacts" ("1 contact",
  "No contacts"), and a search button (`search`). The search button expands an app bar with search (DESIGN §15
  row 23); back or the field's close returns to the title.
- **Top rows,** as a segmented list with 40 dp `primary` icon circles: **New contact** (`person_add`) and **Join via
  invite link** (`link`). New group joins them with item 22. They hide while a search is typed.
- **"Message yourself":** under the top rows, the owner's own row: their photo, "You" and "Message yourself". A tap
  opens the "You" chat. It shows when the core knows the owner's own number.
- **"Contacts on WhatsApp":** a section header, then one 68 dp row per saved contact: 48 dp avatar, the name by the
  F-CON-1 rule (for a saved contact, the address-book name), and the formatted number on the second line (intent
  question 1: About is not fetched for every contact). The owner's own account is not listed here.
- **Order:** by name, ignoring case and accents, in the device language's order. Names that do not start with a
  letter come last under "#".
- **The fast scroller** (F-CON-4): the letters that have contacts, then "#", down the end edge in `labelSmall`. A
  tap or drag on a letter jumps to its first contact and shows the letter in a bubble beside the finger; haptic
  `SEGMENT_TICK` on each change. It hides while a search is typed. TalkBack users get the section headers as
  headings instead.
- **A tap on a contact** opens that person's chat, a new and empty one if they never talked (the chat is made on
  this device as item 15 makes it; nothing reaches WhatsApp until a message is sent).
- **Search** (the field reads "Search name or number"): matches a contact whose name contains the query, ignoring
  case and accents, or whose number contains the query's digits (spaces, "+", "-" and brackets ignored). Matches
  keep the A to Z order. The matched part of a name is bold `primary`, as in item 18.
- **Message a number** (intent question 5): when the query is a phone number (see "Numbers") that no listed
  contact has, the first row reads "Message +91 98765 43210" with a `chat` icon. A tap asks WhatsApp through item
  15's number check:
  - while checking, the row's icon becomes a small loading indicator and the row reads "Checking…";
  - on WhatsApp: the chat opens under the number WhatsApp answers with; nothing is saved;
  - not on WhatsApp: the row reads "This number isn't on WhatsApp", in `error`;
  - the check failed: "Couldn't check this number. Try again.", and a tap tries again;
  - not connected: "Connect to WhatsApp to message a number", and nothing is sent.
  A number that is a listed contact shows that contact instead. The owner's own number opens the "You" chat.
- **Empty:** with no saved contacts, the list area reads "No contacts on WhatsApp yet" and "Contacts you save on
  your phone or here appear in this list." A search with no match and no number reads "No results for “query”".
- **Live:** names and contacts that arrive while the screen is open (the core's contact sync) update the list in
  place; the scroll position stays.

### Numbers

- **What counts as a number:** 7 to 15 digits after the optional "+", with spaces, "-" and one pair of brackets
  allowed, and not starting with 0 after the country code, as the core reads numbers.
- **Without "+",** a number is read in the owner's own country: the owner's country code is put in front and one
  leading 0 is dropped (spec question 2). With "+" it is read as typed.
- **Shown** as the number formatted for its country, as spec 015 formats numbers ("+91 98765 43210").

### New contact (part 2)

- **Opened from** the menu, New chat's top row, a received contact card's "Add contact" (item 20, with the name
  and number filled in) and contact info's "Add to contacts".
- **Screen** (DESIGN NewContact): close (`close`) and the title "New contact"; a Clover 132 `tertiaryContainer`
  placeholder with `person`; the fields **First name**, **Last name**, **Country** and **Phone**; the check line;
  the "Sync to phone" switch and its card; the CTA **Save contact** at the bottom, above the keyboard.
- **Country:** a dropdown of countries by name with their calling code ("India +91"), searchable, defaulting to the
  owner's own country. Pasting or typing a number that starts with "+" into Phone sets Country from it and keeps
  the rest in Phone.
- **The check line,** under the number, as the owner types; ZapFast asks once typing has paused for 600 ms and the
  number is complete (see "Numbers"):
  - nothing while the number is incomplete;
  - "Checking…" with a small loading indicator;
  - "This number is on WhatsApp" with a Cookie6 28 `tertiary` check;
  - "This number isn't on WhatsApp", in `error`, with `error` on the field;
  - "Couldn't check this number." with a "Try again" text button;
  - "Connect to WhatsApp to check this number";
  - "Already in your contacts as Maya Rodriguez" when WhatsApp's number is a saved contact's: Save then renames
    that contact.
  A newer number cancels the older check; only the answer for the number on screen shows.
- **Sync to phone** (intent question 6): a switch row "Sync to phone", on by default, with the card under it reading
  "Saved to your WhatsApp contacts and synced with your phone." when on and "Saved to your WhatsApp contacts on
  this account only." when off.
- **Save contact** is enabled when First name is not blank and the check line says the number is on WhatsApp (or
  already a contact). A tap shows a loading indicator in the button and saves the contact through WhatsApp under the
  number WhatsApp answered with: the full name is "First Last" (Last left out when blank) and the short name is the
  first name.
  - **Saved:** "Maya Rodriguez saved" shows on the next screen, and the person's chat opens (new and empty if they
    never talked). The new name shows at once in the list, the conversation and New chat.
  - **Not saved:** the form stays, filled in, with "Couldn't save this contact. Try again." under the button.
  - **No answer in 20 seconds:** the form stays with "Couldn't confirm the save. Check New chat before trying
    again.", because a late save may still land.
  - **Not connected** when Save is tapped: "Connect to WhatsApp to save this contact", nothing sent.
- **Leaving** with anything typed asks "Discard this contact?" with "Keep editing" and "Discard".

### Edit contact (part 2)

- **Opened from** contact info's edit button (`edit`, spoken "Edit contact") on a saved contact (intent question
  7). The same form, titled "Edit contact", with First name and Last name filled in from the saved name (the short
  name as First name and the rest of the full name as Last name; the whole full name in First name when it has no
  short name). Country and Phone are shown, not editable, and there is no check line.
- **Save** sends the new name the same way and returns to contact info, which shows it. Same failures as New
  contact. The switch is shown, on by default.
- **Delete a contact** is not offered; the owner deletes contacts on the phone (intent question 7), and the core's
  contact sync removes the name here.

### Join via invite link (part 2)

- **Opened from** the menu and New chat's top row: a dialog "Join a group" with a field "Invite link" and a "Paste"
  button that pastes the clipboard (only on that tap), "Cancel" and "Next".
- **Next** is enabled when the field holds a WhatsApp group invite link, as item 15 reads them; otherwise the field
  says "This isn't a group invite link". Next closes the dialog and opens item 15's invite sheet for that link, which
  previews the group and joins it as spec 030 says, with its own words for every failure.

### Opening contact info (part 3)

- **The header:** in a 1:1 conversation, a tap on the top bar's avatar and name opens the person's contact info
  (step 3a's top bar; spoken "Contact info"). A group's header is not tappable until item 22 (intent question 9).
- **Mentions:** a tap on a mention in a message opens that person's contact info, in a 1:1 or a group, whether or
  not they are a saved contact. A mention of the owner opens nothing.
- **The "You" chat:** its header opens the owner's own contact info (see below).
- **Transition:** the avatar moves to the hero as a shared element, on step 3b's shared X axis; fade only under
  reduced motion.

### Contact info (part 3)

DESIGN ContactInfo, top to bottom:

- **Top bar:** back; then the edit button for a saved contact, or **Add to contacts** (`person_add`) for someone
  else, which opens New contact with the number filled in; and an overflow menu (`more_vert`) with **Copy number**,
  which copies the number as shown and says "Number copied" where the system does not show its own copy notice.
- **Hero:** the photo as a Cookie9 148 avatar, slowly "breathing" (DESIGN ContactInfo; still under reduced motion),
  opening the full view (see "Profile photos").
- **Name** in `headlineMedium`, by the F-CON-1 rule; for someone not saved, the profile name with its "~" and,
  under it in `bodyMedium`, "Not in your contacts".
- **Number,** formatted, in `bodyLarge`. A person known only by a privacy id, whose number WhatsApp has not given
  this device, shows no number line, and the overflow has no Copy number.
- **About** (F-CON-3; intent question 1): the person's About text under the number in `bodyMedium`, up to 3 lines,
  with "more" to expand. It is asked for each time contact info opens while connected. No line shows while it loads,
  when the person has none, hides it from the owner, or when not connected. It is not stored on this device.
- **Actions:** a connected button group, 72 dp tall on `surfaceContainerHigh` with `primary` icons (DESIGN §15 row
  14): **Message** (`chat`), which opens the person's chat (or goes back to it when contact info was opened from it),
  and **Search** (`search`), which opens item 18's search in that chat. Voice and Video join with item 25.
- **Media, links and docs:** a row "Media, links and docs" with the count of items in all three tabs at its end
  ("214", "500+" when a tab holds more than 500) and `chevron_right`, opening the screen below. Under it, a carousel
  of the 10 newest photos and videos (DESIGN §15 row 27), each opening the viewer at that item. With no media the
  carousel is left out; with nothing in any tab the row reads "No media, links or docs" and opens nothing.
- **Starred messages:** a row with `star` opening item 18's Starred screen for this chat.
- **Groups in common:** a header "2 groups in common" ("1 group in common"), then one row per group the owner and the
  person are both members of: the group's avatar, name and its members' first names ("You, Ada, Ben and 3 others").
  A tap opens the group's conversation (group info is item 22). Groups the owner has left are not listed. Left out
  entirely when there are none.
- **Settings group,** a segmented list:
  - **Notifications** (`notifications`): "On", "Muted until Fri 18:30", or "Muted" at its end. A tap when not muted
    opens item 17's mute dialog for this chat; when muted, a dialog "Unmute notifications?" with "Cancel" and
    "Unmute". Both need a connection, as spec 032 says ("Connect to WhatsApp to mute this chat").
  Disappearing messages and Lock chat join with item 23, Export chat with item 27.
- **Danger group,** a segmented list in `error`:
  - **Block Maya** (`block`), or **Unblock Maya** when blocked; see "Block and unblock".
  - **Clear chat** (`cleaning_services`): item 17's clear dialog for this chat; once the phone agrees, contact info
    stays and its media row empties.
  - **Delete chat** (`delete`): item 17's delete dialog for this chat; once the phone agrees, ZapFast returns to the
    chat list.
  The block row and clear and delete use the first name, cut at 20 characters with "…".
- **Live:** a rename, a new photo, a block or unblock made on the phone, a mute change and new media update the
  screen in place.

### The owner's own contact info

- Opened from the "You" chat's header. It shows the owner's photo, "You", their number and their own About (which
  the core already reads), Message, Search, media, Starred, Notifications, Clear chat and Delete chat, and Copy
  number in the overflow. It has no edit or Add to contacts, no groups in common and no block row.

### Block and unblock (part 3)

- **Block:** a tap asks "Block Maya?" with "Blocked contacts can't call you or send you messages. This also blocks
  them on your phone." and "Cancel" and "Block" (in `error`). Block sends it to WhatsApp; the row shows a loading
  indicator until WhatsApp answers, then reads "Unblock Maya" and "Maya blocked" shows.
- **Unblock:** a tap unblocks at once (no dialog, as WhatsApp does), with the same loading state, then "Maya
  unblocked".
- **The block list** is read from WhatsApp when contact info opens and the list is not known yet. Until it is known
  the row is disabled with "Checking…" as its supporting text.
- **Not connected:** the row is enabled; a tap says "Connect to WhatsApp to block or unblock contacts." and sends
  nothing (the core's words).
- **Refused:** "Couldn't change this contact's block. Try again, or use WhatsApp on your phone." (the core's words);
  the row keeps its old state.
- **Who can be blocked:** a person, by number or privacy id. Not the owner and not a group; those screens have no
  block row.

### A blocked person's conversation (part 3, spec question 1)

- While a person is blocked, their conversation's composer is replaced by a bar reading "You blocked this
  contact." with an **Unblock** button, which unblocks as above. Received history stays readable. The core already
  refuses to send to a blocked person; this bar says why before the owner types.

### Media, links and docs (part 4)

DESIGN MediaDocs (F-MED-9):

- **Top bar:** back and the chat's name. The select button in the design is not shown: selecting several items to
  forward, star or delete is item 11's message actions, which add it.
- **Tabs:** a connected button group **Media | Links | Docs** (DESIGN §15 row 14); Media first. Switching fades
  through.
- **Media:** photos and videos (GIFs as videos), newest first, under month headers ("November", "October 2025" for
  an earlier year), in a 3-column grid with 4 dp gaps; tiles have radius 6 and each section's outer corners 20.
  Tiles show the thumbnail the conversation shows; videos carry a duration badge ("0:34"); a starred message's tile
  shows a white `star` once messages carry their star (item 18). A tap opens the viewer at that item, paging through
  the chat's album as spec 019 says.
- **Links:** one row per link in a message, newest first, under month headers: the link's site in `titleMedium`,
  the address in `bodySmall`, the date. A tap opens it as item 15 opens links. A long press opens the message in the
  conversation.
- **Docs:** one row per document, newest first, under month headers: the file type icon, the file name, its size
  and type ("2.4 MB · PDF") and the date. A tap opens the document as the conversation does (downloading it first,
  with progress, as spec 019 says).
- **Each tab's empty state:** "No media", "No links", "No docs".
- **More than 500:** the core lists the newest 500 of each; past that, the tab ends with "Showing the newest 500.
  Older items are in the chat."
- **What it lists:** what the local database holds for the chat; older history fetched later in the conversation
  appears here after. Stickers, voice notes, audio, deleted and view-once messages are not listed (the core leaves
  them out).
- **Live:** when the chat's media, documents or links change (a new one, a delete, a clear), the open tab reloads
  and keeps its position.

### Accessibility

- Every new button has a spoken label as listed. New chat rows read "Maya Rodriguez, +91 98765 43210". The fast
  scroller is skipped by TalkBack, which uses the section headings. Media tiles read "Photo, 12 November" or "Video,
  34 seconds, 12 November". The check line is a live region.
- At 200 % text, New chat rows grow taller, never cut the name; contact info's action buttons stack their labels
  under the icons and stay in one row; the FAB menu's pills grow. Right to left mirrors every screen.
- Rotation keeps the typed form, the search query, the open tab and the scroll position.

### Bridge (module 10)

- **Commands:** fetch a profile photo (small or full); fetch a person's About (the fork change); save a contact
  (id, full name, short name, sync to phone); read the block list; block or unblock; list a chat's media,
  documents and links (with a request number). Item 15's number check, open-by-number and invite commands, and item
  17's mute, clear and delete, are reused, not added again.
- **Events:** a photo (id, small or full, the file or none); an About (id, the text or none); a contact saved, or
  not saved with the reason; the block list with whether it is known, whether a change is on its way and the last
  failure (not connected or refused), replacing today's event that carries only the ids; a chat's media, documents
  and links with their "more than 500" flags, or why they could not be listed; a chat's media changed.
- **The fork change** (intent question 1), one fork pull request: a command that asks WhatsApp for one person's
  About and an event that answers with it or with none. It uses the same WhatsApp request the core already makes for
  the owner's own About. Nothing else in the fork changes; the core is moved to the new commit once.
- **Saving a contact** reads the core's own words to tell saved from not saved, as item 15 does for the number
  check: the core gives no result event of its own.
- The fake core does each of these, including no photo, hidden About, refusals, failures and not connected.

## What will not change

- **The F-CON-1 name rule,** as item 9 built it.
- **The list's order, rows and badges** (specs 015 and 032, as step 3b leaves them): only avatars change.
- **Reading the phone's own contacts:** not done (F-CON-1); no contacts permission.
- **Deleting a contact:** on the phone only (intent question 7).
- **Group info, New group and the header tap in groups:** item 22. **Disappearing messages, Lock chat and the
  Blocked list in Settings:** item 23. **Voice, Video and the New call picker:** item 25. **Export chat:** item 27.
- **Report:** WhatsApp's "Report" is not offered; the core cannot report.
- **Notifications** (item 16) keep their own avatars; using these photos there is item 16's choice.
- **The core's number check, invite sheet, mute, clear and delete:** items 15 and 17's behaviour and words.
- **Permissions:** none added.

## Rules and edge cases

- **Duplicate names** in New chat are both listed; the number tells them apart.
- **A person with both a number and a privacy id** is one row and one contact info, under the id the core uses for
  their chat.
- **Very long names** are cut with "…" on one line in rows and wrap to two lines in contact info's hero name.
- **Accents and scripts:** search ignores accents ("José" finds "Jose"); non-Latin names sort in the device
  language's order and fall under "#" in the scroller when they do not start with a Latin letter.
- **A contact renamed or removed on the phone** while New chat or contact info is open updates in place; a removed
  contact's contact info stays open and shows them as not saved.
- **Saving a number already saved** renames that contact; it never makes a second one.
- **Two Save taps** while the first is on its way send nothing new. Two Block taps likewise.
- **The number WhatsApp answers with can differ from the one typed;** the chat opens and the contact saves under
  WhatsApp's.
- **A mention of someone ZapFast has no name for** opens contact info with the number as the name.
- **Signed out (unlinked):** these screens close with the rest of the app, as spec 007 says.
- **Logs:** each action logs its kind and outcome only: no id, name, number, About, link, file name or path (PRD
  F-SEC-8). Photos, About texts and names never go into fixtures or screenshots; tests use DESIGN §12 sample data.

## Alternatives considered

- **List everyone the core knows,** including people known only from groups: hundreds of strangers would crowd the
  list; WhatsApp lists saved contacts only, and search still messages any number (intent question 5).
- **About on every New chat row,** as DESIGN NewChat draws: one WhatsApp request per contact on every open; the
  number is shown instead (intent question 1).
- **A fork change for the save result** instead of reading the core's words: a second fork change for one message;
  item 15 already reads the core's words the same way, and a test pins them.
- **Photos only on this item's screens:** a person would have a photo in contact info and initials on the list
  (intent question 2).
- **Store About on this device:** it would show offline, but it is another person's text kept with no way for them
  to change it here; it is asked for when shown instead.
- **A confirmation before unblocking:** WhatsApp has none; unblocking is easy to undo.
- **Check the number only on Save:** the owner would find out after typing the name; the design checks as they type.

## Risks and limits

- **Blocking reaches the person's own WhatsApp** (calls, messages and presence stop). Limited by the dialog that
  says so, and by hands-on runs only on a number the owner names, unblocked again at the end (intent question 10).
- **Saving and renaming change the real account and the phone's address book.** Limited by the switch, saving only
  on Save, and runs only on a number the owner names, with the name put back.
- **Clear and delete cannot be undone,** as spec 032 says; hands-on only on a test chat made for the run.
- **A late save after 20 seconds:** the form says it could not confirm; the contact may appear in New chat a moment
  later, which the message tells the owner to check before trying again.
- **Reading the core's words for the save result:** if the fork changes them, the form would show "Couldn't save"
  for a save that worked. A bridge test pins the words against the core.
- **Groups in common is only as complete as the core's member lists:** a group whose members this device never
  learned can be missing. ZapFast desktop has the same limit.
- **Photo traffic:** small photos are fetched only for avatars on screen and kept 24 hours; scrolling a long list
  asks for many at once, which the core queues.
- **About through the fork:** WhatsApp may answer with nothing when the person's privacy hides it; the line is then
  left out, never an error.

## Acceptance criteria

| ID | When | Then | Checked by |
|---|---|---|---|
| AC-1 | Avatars on the list, header, group senders, New chat and contact info for people and groups with a photo, without one, hidden, before the answer, while not connected | Photo when known; initials otherwise; initials then fade-in when it arrives; no size change; no fade under reduced motion | Screenshot tests on the fake core; UI test |
| AC-2 | The list scrolls through 300 chats | A small photo is asked for each avatar drawn, once per visit, none for rows never shown | View model test on the fake core |
| AC-3 | Tap the hero with a photo, without one; back; swipe down | Full view in Cookie9 with the name; small photo until the full one; not tappable without a photo; closes | UI test; screenshot test |
| AC-4 | The FAB on Chats, other tabs, in selection and in search; open the menu; each item; close, back, scrim | Shown only on Chats outside selection and search; three items in order; each opens its screen; all three close it | UI test; screenshot tests light and dark, right to left |
| AC-5 | New chat with 0, 1 and 214 saved contacts, people known only by profile name, the owner's own account | Subtitle counts; only saved contacts listed, A to Z, "#" last; "Message yourself" row; the owner not in the list; empty state words | View model test; screenshot tests |
| AC-6 | Fast scroller: tap and drag letters | Jumps to each letter's first contact; bubble; `SEGMENT_TICK` per change; hidden while searching | UI test |
| AC-7 | Search by part of a name, an accented name, digits of a number | Matches as "Search" says, A to Z kept, match bold; top rows hidden | View model test |
| AC-8 | Type a number: a contact's, the owner's, unknown on WhatsApp, not on WhatsApp, check failed, not connected; with and without "+", with a leading 0 | Contact row; "You" chat; "Message +…" then the chat opens with nothing saved; "This number isn't on WhatsApp"; "Couldn't check this number. Try again."; "Connect to WhatsApp to message a number"; read in the owner's country without "+" | View model tests on the fake core |
| AC-9 | Tap a contact with a chat, an archived chat, no chat | That chat opens; a new empty chat for one with none, nothing sent to WhatsApp | Repository test on the fake core |
| AC-10 | New contact: type a number in parts; change it mid-check; each check answer; a number already saved | The check line in each state's words after 600 ms; only the latest answer shows; "Already in your contacts as …" | View model tests on the fake core |
| AC-11 | New contact: Save enabled states; Save with sync on and off; saved; not saved; no answer in 20 s; not connected; two taps | The core gets the full name, short name and switch value under WhatsApp's number; chat opens with "… saved"; each failure's words; one save sent | View model tests on the fake core |
| AC-12 | Paste "+44 20 7946 0000" into Phone; change Country; leave with text typed | Country set from it; discard dialog | UI test |
| AC-13 | Edit contact on a saved contact with and without a short name; save; fail | Fields filled as "Edit contact" says; number not editable; new name shown in contact info; failure words | View model test on the fake core |
| AC-14 | Join via invite link: paste a link, a group link with text around it, a chat link, nothing; Next | Next enabled only for a group invite link; "This isn't a group invite link"; item 15's invite sheet opens | UI test on the fake core |
| AC-15 | Tap the header in a 1:1, a group, the "You" chat; tap mentions of a contact, a stranger, the owner | Contact info for the 1:1 and the "You" chat; nothing for a group; contact info for both mentions; nothing for the owner | UI test |
| AC-16 | Contact info for a saved contact, someone not saved, someone with only a privacy id, the owner | Rows as "Contact info" and "The owner's own contact info" list; edit or Add to contacts; "Not in your contacts"; no number line; no block for the owner | Screenshot tests light and dark, 200 % text, right to left |
| AC-17 | About: has one, long, none, hidden, not connected, the answer arrives late | Shown, 3 lines with "more"; no line for the others; appears when it arrives; not stored | View model test on the fake core; Rust unit test of the fork command |
| AC-18 | Groups in common with 0, 1 and 4 shared groups, one left | Header counts; left group not listed; section gone at 0; tap opens the group | View model test |
| AC-19 | Notifications row unmuted, muted until a time, muted always; tap each; not connected | Values as listed; mute dialog; unmute dialog; connection words | View model test on the fake core |
| AC-20 | Block, unblock, list not known, not connected, refused, a block made on the phone | Dialog words; loading then the new row and message; "Checking…" disabled; the core's two messages; row follows the phone | View model tests on the fake core |
| AC-21 | A blocked person's conversation; Unblock from its bar | The bar replaces the composer; unblock restores it | UI test on the fake core |
| AC-22 | Clear and delete from contact info; the phone agrees | Item 17's dialogs; media row empties after clear; back to the list after delete | View model test on the fake core |
| AC-23 | Media, links and docs with each tab full, empty, over 500; months across a year; a new item arrives; tap a photo, video, link and doc | Grid and rows as listed; empty words; the 500 footer; month headers with the year when earlier; reload keeps position; viewer, link, document open | View model tests; screenshot tests; UI test |
| AC-24 | The bridge on sample data | Every new command reaches the core; each event maps, including the core's save words and the block list's state; `Debug` prints no id, name, number, About or path | Rust unit tests in `zapfast-ffi` |
| AC-25 | Hands-on on the owner's phone (intent question 10) | Contact info, photos, About, media and groups in common on the test contact chat; New chat and Message a number on the owner's own number; save and rename only a number the owner names, name put back; block and unblock only a number the owner names, unblocked at the end; clear and delete only a test chat made for the run; each shows on the primary phone | Hands-on checklist |
| AC-26 | Logs during each action | No id, name, number, About, link, file name or path | Unit tests of `toString`s; logcat on the phone |

## Concerns

- **DESIGN NewChat** shows About on each row; this spec shows the number (intent question 1). **DESIGN
  ContactInfo** shows Voice, Video, Disappearing, Lock chat and Export chat, which come with items 25, 23 and 27
  (intent question 3), and shows no About, Starred, groups in common, clear or delete, which this spec adds from
  PRD F-CON-3 and §11.4. **DESIGN MediaDocs** shows a select button that waits for item 11. **DESIGN NewContact**
  has no "Sync to phone" switch (intent question 6). The plan updates DESIGN §11's lines for these screens to match.
- **PRD F-CON-3** lists disappearing, export and lock in contact info; they come with their items (intent question
  3, owner's yes).
- **Spec 030** (item 15) owns the number check and the invite sheet; this spec opens them from new places and adds
  no words to them.
- **The bridge's block-list event changes shape.** No screen reads it today; the change is recorded in system
  review 10.
- **Overlaps** (2026-12-22): step 3a owns the conversation's top bar where the header tap goes; step 3b owns the
  chat list where the FAB sits and the shared transitions; item 17 owns the mute, clear and delete dialogs; item 18
  owns in-chat search and the Starred screen; item 20 opens New contact from a contact card; item 22 adds New group,
  group info and reuses Media, links and docs. None of their documents is edited here.

## Questions for the owner

1. **A blocked person's conversation.** While someone is blocked, the core refuses to send to them, but the
   conversation looks normal until a send fails. Replace the composer with "You blocked this contact." and an
   Unblock button, as WhatsApp does? Recommendation: yes; it is small and says why before you type.
   **Answer (role, date):**
2. **A number typed without "+".** In New chat's search and New contact's Phone, read a number without "+" as a
   number in your own country (your country code in front, one leading 0 dropped)? Recommendation: yes, so a local
   number works as you'd write it; with "+" it is read as typed.
   **Answer (role, date):**
3. **EGM review.** Run the EGM review on this spec before you accept it (installed for this session only)?
   Recommendation: run it, since this item blocks people and saves contacts on the real account.
   **Answer (role, date):**

## Revisions

None.
