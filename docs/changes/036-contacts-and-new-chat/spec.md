# Spec: contacts, new chat and contact info

**Status:** Accepted (owner, 2026-12-22)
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
**EGM review:** spec 2026-12-22: 0 blocker, 53 major, 63 nit; 92 fixed, 2 contested, 12 escalated, 10 declined

<!-- Status becomes: Accepted (owner, YYYY-MM-DD) | Superseded by change NNN.
     EGM review becomes the result line written by the egm-gate skill, or: skipped (role, YYYY-MM-DD): reason.
     It must be one of those two before the status is Accepted.
     Behaviour as a user or caller sees it. How to build it belongs in plan.md. -->

## Summary

The owner can start a chat from ZapFast. A new-chat button on the chat list opens a menu with New chat, New contact
and Join via invite link. New chat lists the owner's saved contacts A to Z and can message any number on WhatsApp;
New contact checks a number and saves it to WhatsApp's contacts, and to the phone's address book when the owner
chooses. Tapping a 1:1 chat's header opens contact info, with the person's photo, number and About, their media,
links and documents, the groups the owner shares with them, mute, block, clear and delete. Avatars inside ZapFast's
screens show profile photos, with initials when there is none; notifications keep their own.

## Words used here

- **From [spec 019](../019-media-receive/spec.md#words-used-here):** the owner, the core (the Rust engine ZapFast
  runs on), the fork (the owner's copy of the core), the bridge (what passes commands and events between the core and
  the Android app), the fake core (the bridge's stand-in in tests), the primary phone, this device, the viewer (item
  12's full-screen photo and video viewer). **The local database** is the core's store of chats, messages and
  contacts on this device (spec 032's word).
- **From [spec 015](../015-chat-list/spec.md):** the list (the chat list). **From
  [spec 032](../032-chat-list-actions/spec.md#words-used-here):** connected (the core's link state is Connected or
  Syncing), the mute dialog, the clear and delete dialogs.
- **From [spec 030](../030-share-and-links/spec.md):** the number check (WhatsApp says whether a number is on
  WhatsApp and under which number), opening a chat by number, and the invite sheet (DESIGN InvitePreview).
- **A person's name** follows PRD F-CON-1, as item 9 built it: the phone's address-book name; else their WhatsApp
  profile name with "~" before it ("~Ada"); else the chat's own name unless it is only digits; else their number,
  formatted; else "Unknown". The owner's own account reads "You". **Their first name** is the first word of that
  name, without the "~".
- **A privacy id** is the id WhatsApp gives a person in place of their number (an `@lid` id); a person known only by
  one has no number on this device.
- **The "You" chat** is the owner's 1:1 chat with their own number.
- **ZapFast desktop** is the core's own desktop app. Where this spec follows it, it says so.
- **Numbering.** A build-order item is a row of [the build order](../../README.md#build-order); its documents are a
  numbered change under `docs/changes/`, with a triage row (TR-nnn). Items used here: item 9 names (spec 015), item
  11 message actions, item 12 media viewer (spec 019), item 13 media send, item 14 voice notes, item 15 share and
  links (spec 030), item 16 notifications, item 17 chat-list actions (spec 032), item 18 search and starred, item 20
  polls, locations and contact cards, item 22 groups, item 23 privacy and security, item 25 calls, item 27 export,
  item 28 profile. Spec 007 is onboarding and linking; spec 018 is the composer. **Step 3a** and **step 3b** are
  [change 020](../020-expressive-overhaul/spec.md)'s conversation step (TR-052, change 025) and chat list and shell
  step (TR-053, change 026).
- **A saved contact:** a person the core has an address-book name for (its "full name"), whether it came from the
  phone through WhatsApp's contact sync or was saved on WhatsApp only. Someone known only by their profile name is
  not a saved contact.
- **A person's chat:** the 1:1 chat with that person, listed or not, archived or not, or not made yet.
- **The test contact chat:** the 1:1 chat the owner names for a hands-on run. Its name and number never go into
  the repository.
- **Design words** (Cookie9, Clover, connected button group, segmented list, colour roles such as `primary`,
  `SEGMENT_TICK`) are DESIGN.md's Material 3 Expressive vocabulary; the cited DESIGN line gives each value.
- **Spec question N** is a question in this spec's "Questions for the owner"; **intent question N** is one in
  [the intent](intent.md).

## Decisions taken from the intent

- A contact's About is shown, through one fork change (intent question 1).
- Profile photos come across the bridge in this item and show in ZapFast's avatars, with initials while loading or
  when there is none (intent question 2).
- Contact info has the rows listed under "Contact info"; voice and video (item 25), Disappearing and Lock chat
  (item 23) and Export chat (item 27) are added by their items and not shown before (intent question 3).
- Media, links and docs is built here as a whole screen; group info (item 22) reuses it (intent question 4).
- New chat lists saved contacts only, plus "Message" for a typed number on WhatsApp, saving nothing (intent
  question 5).
- New contact has the switch intent question 6 called "Save to phone", on by default. This spec labels it "Sync to
  phone", WhatsApp's own word for it.
- A saved contact is renamed from contact info's edit button; a contact is deleted on the phone only (intent
  question 7).
- The menu and New chat's top rows are New chat, New contact and Join via invite link; New group comes with item 22
  (intent question 8).
- A group's header and a group's own name are not tappable until item 22; a mention in a group opens that person's
  contact info (intent question 9).
- Hands-on runs use the chats and numbers listed under AC-25 (intent question 10).

## Slices

The plan may build these one after another; each works without the next. (Slices are not the plan's part 1 and
part 2, which split bridge and data work from screens.)

- **Slice A, photos:** profile photos across the bridge and in every avatar of ZapFast's screens.
- **Slice B, new chat:** the new-chat button and its menu, New chat, Message a number, New contact, Join via invite
  link.
- **Slice C, contact info:** the header and mention taps, contact info, the full photo view, Edit contact, About,
  block, mute, clear and delete, groups in common, and the blocked conversation's Unblock button.
- **Slice D, media, links and docs:** the full screen and contact info's row and carousel. Before slice D, contact
  info shows no media row.

## What will change

### Profile photos (slice A)

- **Where:** every avatar ZapFast's own screens draw for a person or a group shows that person's or group's profile
  photo: chat list rows, the conversation's top bar, sender avatars in a group conversation, New chat rows, contact
  info's hero, groups in common, and any screen built before this item that draws an avatar (item 15's share sheet
  and Direct Share shortcuts, item 18's search results, item 17's selection, item 11's message info and forward
  list). The own-avatar chip in the search bar (DESIGN Chats) shows the owner's own photo. Notifications are the
  exception (see "What will not change").
- **Initials:** an avatar shows the initials and colour it shows today until its photo is known, and keeps them
  when the person or group has no photo, hides it from the owner, or the photo could not be fetched. A photo that
  arrives fades in at ZapSpeed fast (no fade under reduced motion); it never changes the avatar's size or shape.
- **When photos are fetched, in order:**
  1. ZapFast asks the core for a small photo when its avatar has stayed on screen for 300 ms after scrolling stops,
     not for every chat at start and not for rows a fast scroll passes over. It asks for each person or group at
     most once per screen visit, and has at most 4 requests on their way at once.
  2. The core answers at once with the photo it keeps on this device. A kept photo less than 24 hours old is the
     answer, and WhatsApp is not asked.
  3. When the kept photo is older or there is none, the core shows the older one (if any) and asks WhatsApp; a new
     photo replaces it on screen when it arrives.
  4. While not connected, the core waits and asks once connected.
- **No new permission, no new setting.** Photos are kept by the core on this device as it keeps them for ZapFast
  desktop (see "Risks and limits").

### The new-chat button and its menu (slice B)

- **The button** (DESIGN Chats, ChatsFab; §15 row 16): a Medium expressive FAB (`add_comment`, spoken "New chat") at
  the bottom end of the chat list, above the floating nav bar. It shows only on the Chats tab, and hides in item
  17's selection mode and item 18's expanded search.
- **The menu:** a tap opens the FAB menu over a `surface` scrim at 82 %, end-aligned. From the button upward it
  holds **New chat** (`chat`), **New contact** (`person_add`) and **Join via invite link** (`link`), as 56 dp
  `primaryContainer` pills, with the button turned into a 64 dp `primary` close button (`close`, spoken "Close
  menu"). A tap on an item opens its screen and closes the menu; close, system back and a tap on the scrim close
  it. TalkBack reads it as a menu of three items, New chat first.

### New chat (slice B)

- **Top bar** (DESIGN NewChat): back, the title "New chat" with the subtitle "214 contacts" ("1 contact",
  "No contacts"), and a search button (`search`). The search button expands an app bar with search (DESIGN §15
  row 23); back or the field's close returns to the title.
- **Top rows,** as a segmented list (DESIGN §15 row 26) with 40 dp `primary` icon circles: **New contact**
  (`person_add`) and **Join via invite link** (`link`). They hide while a search is typed.
- **"Message yourself":** under the top rows, the owner's own row: their photo, "You" and "Message yourself". A tap
  opens the "You" chat. It shows when the core knows the owner's own number.
- **"Contacts on WhatsApp":** a section header, then the saved contacts, one 68 dp row each: 48 dp avatar, the
  person's name, and the formatted number on the second line (intent question 1: About is not fetched for every
  contact). The owner's own account is not listed here.
- **Order and letter headers:** contacts whose name starts with a Latin letter come first, A to Z, ignoring case and
  accents; every other name, in any script or starting with a digit or symbol, comes after them, in the device
  language's order. A small letter header ("A", "B", …, "#") is drawn above each letter's first contact; "#" heads
  the second group.
- **The fast scroller** (F-CON-4): the letters that have contacts, then "#", down the end edge in `labelSmall`. A
  tap or drag on a letter jumps to its header and shows the letter in a bubble beside the finger; haptic
  `SEGMENT_TICK` on each change. It hides while a search is typed. TalkBack skips it; the letter headers are
  headings, so TalkBack moves by heading instead.
- **A tap on a contact** opens that person's chat, a new and empty one if they never talked (the chat is made on
  this device as item 15 makes it, under the contact's name; nothing reaches WhatsApp until a message is sent).
- **Search** (the field reads "Search name or number"): matches a contact when each typed word starts a word of the
  name, in order, ignoring case and accents ("j d" finds "John Doe", as the core's contact search does), or when
  the number contains the query's digits (spaces, "+", "-" and brackets ignored). Matches keep the list's order. The
  matched part of a name is bold `primary`, as in item 18.
- **Message a number** (intent question 5): when the query is a phone number (see "Numbers") that no listed
  contact has, the first row reads "Message +91 98765 43210", the number as read, with a `chat` icon. A tap asks
  WhatsApp through item 15's number check:
  - while checking, the row's icon becomes a small loading indicator and the row reads "Checking…";
  - on WhatsApp: the chat opens under the number WhatsApp answers with; nothing is saved;
  - not on WhatsApp: the row reads "This number isn't on WhatsApp", in `error`;
  - the check failed: "Couldn't check this number. Try again.", and a tap tries again;
  - not connected: "Connect to WhatsApp to message a number", and nothing is sent.
- **A number that is a listed contact's** shows that contact instead of the "Message" row. The owner's own number
  opens the "You" chat.
- **Empty:** with no saved contacts, the list area reads "No contacts on WhatsApp yet" and "Contacts you save on
  your phone or here appear in this list." A search with no match and no number reads "No results for “{query}”".
- **Live:** contacts that arrive or change while the screen is open (the core's contact sync sends the whole list at
  start, then one contact at a time) are merged into the list in place, at most once a second; the scroll position
  stays.

### Numbers (slice B)

- **What counts as a number,** as the core's `util::international_phone` reads it: after taking out spaces, "-",
  one pair of brackets and a leading "+", 7 to 15 digits, the first of them not 0.
- **Without "+"** (spec question 2, owner's yes): one leading 0 is dropped and the owner's country code is put in
  front; the result must then pass the rule above. With "+" the number is read as typed.
- **The owner's country** is found from the owner's own number, matched to onboarding's country list (change 007)
  by the longest calling code that fits. When the owner's number is not known or matches no country, a number typed
  without "+" is not read as a number in New chat, and New contact's Country starts empty.
- **Shown** as the number formatted by the phone's own formatter, as spec 015 shows numbers ("+91 98765 43210").

### New contact (slice B)

- **Opened from** the menu, New chat's top row, a received contact card's "Add contact" (item 20, with the name
  and number filled in) and contact info's "Add to contacts".
- **Screen** (DESIGN NewContact): close (`close`) and the title "New contact"; a Clover 132 `tertiaryContainer`
  placeholder with `person`; the fields **First name**, **Last name**, **Country** and **Phone**; the check line;
  the "Sync to phone" switch and its card; the CTA **Save contact** at the bottom, above the keyboard.
- **Country:** onboarding's country list with each calling code ("India +91") and "Other code…" (1 to 3 digits),
  defaulting to the owner's country. Pasting or typing a number that starts with "+" into Phone sets Country from it
  ("Other code…" when it is not in the list) and keeps the rest in Phone.
- **The check line,** under the number, as the owner types; ZapFast asks once typing has paused for 600 ms and the
  number passes "Numbers":
  - nothing while the number does not pass;
  - "Checking…" with a small loading indicator;
  - "This number is on WhatsApp" with a Cookie6 28 `tertiary` check;
  - "This number isn't on WhatsApp", in `error`, with `error` on the field;
  - "Couldn't check this number." with a "Try again" text button;
  - "Connect to WhatsApp to check this number";
  - "Already in your contacts as {name}" when WhatsApp's number is a saved contact's: Save then renames that
    contact.
- **Only the latest number counts:** each check carries the request number item 15's check already has; a newer
  number makes ZapFast ignore the answer to an older one.
- **Sync to phone** (intent question 6): a switch row "Sync to phone", on by default, with the card under it reading
  "Saves to your WhatsApp contacts and syncs with your phone." when on and "Saves to your WhatsApp contacts on this
  account only." when off. Whether the phone's address book then shows it depends on the primary phone's WhatsApp
  having its contacts permission.
- **Save contact** is enabled when First name is not blank and the check line says the number is on WhatsApp (or
  already a contact). A tap shows a loading indicator in the button and saves the contact through WhatsApp under the
  number WhatsApp answered with: the full name is "First Last" (Last left out when blank) and the short name is the
  first name.
  - **Saved** (the core's save result, spec question 5): a snackbar "{full name} saved" shows on the next screen,
    and the person's chat opens (new and empty if they never talked). The new name shows at once in the list, the
    conversation and New chat.
  - **Not saved:** the form stays, filled in, with "Couldn't save this contact. Try again." under the button.
  - **No answer in 20 seconds:** the form stays with "Couldn't confirm the save. Check New chat before trying
    again." If the save lands later while the form is open, the form goes on as Saved.
  - **Not connected** when Save is tapped, or the connection drops before an answer: "Connect to WhatsApp to save
    this contact", nothing more sent.
- **Leaving** with anything typed asks "Discard this contact?" with "Keep editing" and "Discard".

### Join via invite link (slice B)

- **Opened from** the menu and New chat's top row: a dialog "Join a group" with a field "Invite link" and a "Paste"
  button (spoken "Paste link") that reads the clipboard only when tapped, "Cancel" and "Next".
- **Next** is enabled when the field holds a WhatsApp group invite link, as item 15 reads them. When the field
  holds text that is not one, it says "This isn't a group invite link". Next closes the dialog and opens item 15's
  invite sheet for that link, which previews the group and joins it as spec 030 says, with its own words for every
  failure.

### Opening contact info (slice C)

- **The header:** in a 1:1 conversation, a tap on the top bar's avatar and name opens the person's contact info
  (step 3a's top bar; spoken "Contact info"). A group's header is not tappable until item 22 (intent question 9).
- **Mentions:** a tap on a mention in a message opens that person's contact info, in a 1:1 or a group, whether or
  not they are a saved contact. A mention of the owner opens nothing.
- **The "You" chat:** its header opens nothing until item 28 (spec question 7).
- **Transition:** the avatar moves to the hero as a shared element, on step 3b's shared X axis; fade only under
  reduced motion.
- **No chat yet:** opening contact info never makes a chat. For a person with no chat, the rows that act on a chat
  (Search, media, Starred, Notifications, Clear chat, Delete chat) are left out; Message makes the chat as New chat
  does.

### Contact info (slice C)

DESIGN ContactInfo, top to bottom:

- **Top bar:** back; then the edit button (`edit`, spoken "Edit contact") for a saved contact, or **Add to
  contacts** (`person_add`) for someone else, which opens New contact with the number filled in; and an overflow
  menu (`more_vert`, spoken "More options") with **Copy number**, which copies the number as shown and shows a
  snackbar "Number copied" where the system does not show its own copy notice.
- **Hero:** the photo as a Cookie9 148 avatar with DESIGN ContactInfo's slow scale motion (still under reduced
  motion). With a photo, a tap opens the full view; with none, it shows initials and is not tappable.
- **The full view:** the full-size photo on a dark backdrop, clipped to Cookie9 (F-CON-3), with the person's name
  above it and a back button; system back and a downward swipe close it. The small photo shows, enlarged, until the
  full one arrives. It opens from the hero as a shared element; under reduced motion it fades in.
- **Name** in `headlineMedium`, the person's name; for someone not saved, under it in `bodyMedium`, "Not in your
  contacts". A name wraps to two lines, then is cut with "…".
- **Number,** formatted, in `bodyLarge`. A person known only by a privacy id shows no number line, and the overflow
  has no Copy number.
- **About** (F-CON-3; intent question 1): the person's About text under the number in `bodyMedium`, as plain text
  (links in it are not tappable), up to 3 lines, with "more" to expand. It is asked for once each time contact info
  opens while connected, and not again while it stays open. No line shows while it loads, when the person has none,
  hides it from the owner, the request fails, or when not connected. It is not stored on this device.
- **Actions:** a connected button group, 72 dp tall on `surfaceContainerHigh` with `primary` icons (DESIGN §15 row
  14): **Message** (`chat`), which opens the person's chat (or goes back to it when contact info was opened from it),
  and **Search** (`search`), which opens item 18's search in that chat. Voice and Video join with item 25.
- **Media, links and docs** (slice D): a row "Media, links and docs" with a count at its end and `chevron_right`,
  opening the screen below. The count is the three tabs added up ("214"), or "500+" when any tab holds more than
  500. Under the row, a carousel of the 10 newest photos and videos (DESIGN §15 row 27), each opening the viewer at
  that item. With no photos or videos the carousel is left out; with nothing in any tab the row reads "No media,
  links or docs" and opens nothing.
- **Starred messages:** a row with `star` opening item 18's Starred screen for this chat.
- **Groups in common:** a header "2 groups in common" ("1 group in common"), then one row per group the owner and the
  person are both members of, archived and locked groups included: the group's avatar, name and its members' first
  names ("You, Ada, Ben and 3 others"). A member counts as the person when their number or their privacy id is the
  person's. A tap opens the group's conversation (group info is item 22). Groups the owner has left are not listed.
  Left out when there are none.
- **Notifications** (`notifications`), as one segmented row: "On", "Muted until Fri 18:30", or "Muted" at its end. A
  tap when not muted opens item 17's mute dialog for this chat; when muted, a dialog "Unmute notifications?" with
  "Cancel" and "Unmute". Both need a connection, as spec 032 says ("Connect to WhatsApp to mute this chat").
- **Danger group,** a segmented list in `error`:
  - **Block {first name}** (`block`), or **Unblock {first name}** when blocked; see "Block and unblock".
  - **Clear chat** (`cleaning_services`): item 17's clear dialog for this chat; once the phone agrees, contact info
    stays and its media row empties.
  - **Delete chat** (`delete`): item 17's delete dialog for this chat; once the phone agrees, ZapFast returns to the
    chat list.
- **The first name** in the block row, its dialog and its snackbars is cut at 20 characters with "…"; item 17's
  dialogs keep their own names.
- **Live:** a rename, a new photo, a block or unblock made on the phone, a mute change and new media update the
  screen in place. A contact removed on the phone stays open, shown as not saved.

### Edit contact (slice C)

- **Opened from** contact info's edit button on a saved contact (intent question 7). The same form, titled "Edit
  contact". First name and Last name are filled in by the core's `util::editor_names` rule: when the full name
  starts with the short name followed by a space or nothing, the short name is First name and the rest is Last
  name; otherwise the whole full name is First name and Last name is empty. Country and Phone are shown, not
  editable, and there is no check line.
- **The switch** shows "Sync to phone" off (spec question 6): a rename changes the phone's address book only when
  the owner turns it on.
- **Save** sends the new name the same way and returns to contact info, which shows it. Same failures as New
  contact.
- **Delete a contact** is not offered; the owner deletes contacts on the phone (intent question 7), and the core's
  contact sync then shows them as not saved here.

### Block and unblock (slice C)

- **Block:** a tap asks "Block {first name}?" with "Blocked contacts can't call you or send you messages. This also
  blocks them on your phone." and "Cancel" and "Block" (in `error`). Block sends it to WhatsApp; the row shows a
  loading indicator until WhatsApp answers, then reads "Unblock {first name}" and a snackbar "{first name} blocked"
  shows.
- **Unblock:** a tap unblocks without a dialog, as WhatsApp does, with the same loading state, then a snackbar
  "{first name} unblocked".
- **The block list:** until the core says it is known, the row is disabled with "Checking…" as its supporting text.
  When contact info opens and the list is not known, ZapFast asks the core to read it.
- **Not connected:** the row is enabled; a tap says "Connect to WhatsApp to block or unblock contacts." and sends
  nothing.
- **Refused:** "Couldn't change this contact's block. Try again, or use WhatsApp on your phone."; the row keeps its
  old state. These two are the core's two failure kinds, in ZapFast's words.
- **Who can be blocked:** a person, by number or privacy id. Not the owner and not a group; those screens have no
  block row.

### A blocked person's conversation (slice C, spec questions 1 and 4)

- Spec 018 already replaces a blocked person's composer with the line "You blocked this contact."; that stays.
  This item adds an **Unblock** text button at the line's end, which unblocks as above and brings the composer back.
- A send refused because the person is blocked now reads "You blocked this contact. Unblock them to send." in place
  of spec 018's "… Unblock them on your phone to send."

### Media, links and docs (slice D)

DESIGN MediaDocs (F-MED-9):

- **Top bar:** back and the chat's name. The select button in the design is not shown: selecting several items to
  forward, star or delete is item 11's message actions, which add it.
- **Tabs:** a connected button group **Media | Links | Docs** (DESIGN §15 row 14); Media first. Switching tabs
  cross-fades at ZapSpeed fast.
- **Media:** photos and videos (GIFs as videos), newest first, under month headers ("November", "October 2025" for
  an earlier year), in a 3-column grid with 4 dp gaps; tiles have a 6 dp radius and each section's outer corners
  20 dp. Tiles show the thumbnail the conversation shows; videos carry a duration badge ("0:34"); a starred
  message's tile shows a `star` in `onPrimary` once messages carry their star (item 18). A tap opens the viewer at
  that item, paging through the chat's album as spec 019 says.
- **Links:** one row per link in a message, newest first, under month headers: the link's host ("example.com") in
  `titleMedium`, the address in `bodySmall`, the date. A tap opens it as a link in the conversation opens. A long
  press opens the message in the conversation. The core lists links with a preview, a scheme ("https://") or a
  leading "www."; a bare "example.com" without a preview is not listed.
- **Docs:** one row per document, newest first, under month headers: the file type icon, the file name, its size
  and type ("2.4 MB · PDF") and the date. A tap opens the document as the conversation does (downloading it first,
  with progress, as spec 019 says).
- **Each tab's empty state:** "No media", "No links", "No docs".
- **More than 500:** the core lists the newest 500 of each tab; past that, the tab ends with "Showing the newest
  500. Older items are in the chat."
- **What it lists:** what the local database holds for the chat; older history fetched later in the conversation
  appears here after. Stickers, voice notes, audio, deleted and view-once messages are not listed (the core leaves
  them out).
- **Live:** when the chat's media, documents or links change (a new one, a delete, a clear), the open tab reloads at
  most once every 2 seconds and keeps its position.

### Accessibility

- Spoken labels: each button's is given where it is listed. New chat rows read "{name}, {number}". Media tiles read
  "Photo, 12 November" or "Video, 34 seconds, 12 November". New contact's check line is a live region.
- At 200 % text, New chat rows grow taller and a name wraps to two lines before it is cut with "…"; contact info's
  action buttons stack their labels under the icons and stay in one row; the FAB menu's pills grow. Right to left
  mirrors every screen.
- Rotation keeps the typed form, the search query, the open tab and the scroll position.

### Bridge (module 10)

What a caller sees; the plan says how.

- **Slice A:** a command to fetch a person's or group's photo (small or full) and an event with the photo's file or
  none.
- **Slice B:** a command to save a contact (id, full name, short name, sync to phone) and an event saying it was
  saved or not, with the reason (spec question 5). Item 15's number check, open-by-number and invite commands are
  reused.
- **Slice C:**
  - a command to fetch a person's About and an event with the text or none (the fork change);
  - commands to read the block list and to block or unblock;
  - the block-list event grows to say whether the list is known, whether a change is on its way and the last
    failure (not connected or refused). It keeps the ids, so the composer and the chat list's "Draft:" rows, which
    read it today, keep working; while the list is not known they treat no one as blocked, as today;
  - groups in common needs each group's members for archived and locked groups too, which today's chat list event
    leaves out; the plan adds them to item 15's known-chats event;
  - item 17's mute, clear and delete are reused.
- **Slice D:** a command to list a chat's media, documents and links (with a request number), separate from item
  12's album command, and its events: the three lists with their "more than 500" flags or why they could not be
  listed, and "this chat's media changed".
- **The fork change** (intent question 1; spec question 5), one fork pull request: a command that asks WhatsApp for
  one person's About and an event that answers with it or with none, and an event that answers each save with saved
  or not saved. Nothing else in the fork changes.
- The fake core does each of these, including no photo, hidden About, refusals, failures and not connected.

## What will not change

- **The F-CON-1 name rule,** as item 9 built it.
- **The list's order, rows and badges** (specs 015 and 032, as step 3b leaves them): only avatars change.
- **Reading the phone's own contacts:** not done (F-CON-1); no contacts permission.
- **Deleting a contact:** on the phone only (intent question 7).
- **Group info, New group and the header tap in groups:** item 22. **Disappearing messages, Lock chat and the
  Blocked list in Settings:** item 23. **Voice, Video and the New call picker:** item 25. **Export chat:** item 27.
  **The owner's own profile and its About:** item 28.
- **Report:** WhatsApp's "Report" is not offered; the core cannot report.
- **Notifications** (item 16) keep their own avatars; using these photos there is item 16's choice.
- **The core's number check, invite sheet, mute, clear and delete:** items 15 and 17's behaviour and words.
- **Permissions:** none added. **Settings:** none added.

## Rules and edge cases

- **Duplicate names** in New chat are both listed; the number tells them apart.
- **A person with both a number and a privacy id** is one row and one contact info, under the id the core uses for
  their chat.
- **Very long names** are cut with "…" on one line in rows (two lines at 200 % text) and wrap to two lines in
  contact info's name.
- **Accents:** search ignores accents ("José" finds "Jose").
- **A number typed with its country code but no "+"** ("91 98765 43210" by an owner in India) is read as a local
  number; the "Message" row shows the number as read, so the owner can see it and add the "+".
- **Saving a number already saved** renames that contact; it never makes a second one.
- **Two Save taps** while the first is on its way send nothing new. Two Block taps likewise.
- **The number WhatsApp answers with can differ from the one typed;** the chat opens and the contact saves under
  WhatsApp's.
- **A mention of someone ZapFast has no name for** opens contact info named by the F-CON-1 rule: their number, or
  "Unknown" for someone with only a privacy id.
- **Signed out (unlinked):** these screens close with the rest of the app, as spec 007 says.
- **Logs:** each action logs its kind and outcome only: no id, name, number, About, link, file name or path (PRD
  F-SEC-8). Photos, About texts and names never go into fixtures or screenshots; tests use DESIGN §12 sample data.

## Alternatives considered

- **List everyone the core knows,** including people known only from groups: the list would fill with people the
  owner never saved; WhatsApp lists saved contacts only, and search still messages any number (intent question 5).
- **About on every New chat row,** as DESIGN NewChat draws: one WhatsApp request per contact on every open; the
  number is shown instead (intent question 1).
- **Tell a save from the core's status text** instead of a save event: no fork change, but the success text never
  crosses the bridge today and the failure text arrives as a general error; a typed event in the same fork pull
  request as About costs no extra core update (CLAUDE.md, bundle core changes) (spec question 5).
- **Photos only on this item's screens:** a person would have a photo in contact info and initials on the list
  (intent question 2).
- **Store About on this device:** it would show offline, but it is another person's text kept with no way for them
  to change it here; it is asked for when shown instead.
- **A confirmation before unblocking:** WhatsApp has none, and blocking again takes one tap and its dialog.
- **Check the number only on Save:** the owner would find out after typing the name; the design checks as they type.
- **A new blocked bar** in place of spec 018's line: two lines saying the same thing; the button joins the line.

## Risks and limits

- **Blocking reaches the person's own WhatsApp** (calls, messages and presence stop). Limited by the dialog that
  says so, and by hands-on runs only on a number the owner names, unblocked again at the end (intent question 10).
- **Saving and renaming change the real account and, with the switch on, the phone's address book.** Limited by the
  switch (off when editing), saving only on Save, and runs only on a number the owner names, with the name put back.
- **Clear and delete cannot be undone,** as spec 032 says; hands-on only on a test chat made for the run.
- **A late save after 20 seconds:** the form says it could not confirm; the contact may appear in New chat a moment
  later, which the message tells the owner to check before trying again.
- **Other people's photos stay on this device:** the core keeps each fetched photo until a newer one replaces it or
  the account's data goes on unlink, with no age or size limit (ZapFast desktop does the same). They stay out of
  logs, fixtures and screenshots. A size limit would need a fork change and is left to a later item.
- **Photo traffic:** the core sends each request at once and does not limit how many are on their way; ZapFast
  limits it to 4 and asks only for avatars that stay on screen. The first visit to a long list still asks for every
  photo shown.
- **About through the fork:** WhatsApp may answer with nothing when the person's privacy hides it; the line is then
  left out, never an error. The plan checks which WhatsApp request the core uses for the owner's own About and that
  it answers for another person; until then this is an assumption.
- **Groups in common is only as complete as the core's member lists:** a group whose members this device never
  learned is missing. ZapFast desktop has the same limit.

## Acceptance criteria

| ID | When | Then | Checked by |
|---|---|---|---|
| AC-1 | Avatars on the list, header, group senders, New chat, contact info, share sheet, search results, selection, message info, forward list and the own-avatar chip, for people and groups with a photo, without one, hidden, before the answer, while not connected | Photo when known; initials otherwise; initials then fade-in when it arrives; no size change; no fade under reduced motion | Screenshot tests on the fake core; UI test |
| AC-2 | The list scrolls fast through 300 chats, then stops; a second visit; a photo kept under 24 hours | Photos asked only for avatars on screen 300 ms after the scroll stops, once per visit, at most 4 at once; the kept photo shows with no WhatsApp request | View model test on the fake core; Rust unit test |
| AC-3 | Tap the hero with a photo, without one; back; swipe down | Full view in Cookie9 with the name; small photo until the full one; not tappable without a photo; closes | UI test; screenshot test |
| AC-4 | The FAB on Chats, other tabs, in selection and in search; open the menu; each item; close, back, scrim | Shown only on Chats outside selection and search; New chat nearest the button, then New contact, then Join via invite link; each opens its screen; all three close it | UI test; screenshot tests light and dark, right to left |
| AC-5 | New chat with 0, 1 and 214 saved contacts, saved on the phone and on WhatsApp only, people known only by profile name, the owner's own account, Latin, Devanagari and digit-first names | Subtitle counts; only saved contacts listed; Latin names A to Z with letter headers, then "#" and the rest; "Message yourself" row; the owner not in the list; empty state words | View model test; screenshot tests |
| AC-6 | Fast scroller: tap and drag letters; TalkBack | Jumps to each letter's header; bubble; `SEGMENT_TICK` per change; hidden while searching; skipped by TalkBack, headers are headings | UI test |
| AC-7 | Search by part of a name, word starts ("j d"), an accented name, digits of a number | Matches as "Search" says, order kept, match bold; top rows hidden | View model test |
| AC-8 | Type a number: a contact's, the owner's, on WhatsApp but not a contact, not on WhatsApp, check failed, not connected; with and without "+", with a leading 0; the owner's number unknown | Contact row; "You" chat; "Message +…" then the chat opens with nothing saved; "This number isn't on WhatsApp"; "Couldn't check this number. Try again."; "Connect to WhatsApp to message a number"; read in the owner's country without "+"; no "Message" row without "+" when the owner's country is unknown | View model tests on the fake core |
| AC-9 | Tap a contact with a chat, an archived chat, no chat | That chat opens; a new empty chat under the contact's name for one with none, nothing sent to WhatsApp | Repository test on the fake core |
| AC-10 | New contact: type a number in parts; change it mid-check; each check answer; a number already saved | The check line in each state's words after 600 ms; an older answer is ignored; "Already in your contacts as …" | View model tests on the fake core |
| AC-11 | New contact: Save enabled states; Save with sync on and off; saved; not saved; no answer in 20 s, then a late save; not connected; connection lost before the answer; two taps | The core gets the full name, short name and switch value under WhatsApp's number; chat opens with the "saved" snackbar; each failure's words; the late save goes on as saved; one save sent | View model tests on the fake core |
| AC-12 | Paste "+44 20 7946 0000" into Phone; paste a "+" number whose code is not in the list; Country with the owner's country unknown; leave with text typed | Country set to the United Kingdom and Phone keeps the rest; "Other code…" with that code; Country empty; discard dialog | UI test |
| AC-13 | Edit contact on a saved contact whose full name starts with its short name, does not, has no short name; save with the switch off and on; fail | Fields filled by the `editor_names` rule; switch off; number not editable; new name shown in contact info; the switch value reaches the core; failure words | View model test on the fake core |
| AC-14 | Join via invite link: Paste with a link on the clipboard; a group link with text around it, a chat link, an empty field; Next | The clipboard read only on Paste; Next enabled only for a group invite link; "This isn't a group invite link" for the chat link, nothing for the empty field; item 15's invite sheet opens | UI test on the fake core |
| AC-15 | Tap the header in a 1:1, a group, the "You" chat; tap mentions of a contact, a stranger, someone with only a privacy id, the owner, in a 1:1 and in a group | Contact info for the 1:1; nothing for a group and the "You" chat; contact info for the three mentions, the last named "Unknown"; nothing for the owner | UI test |
| AC-16 | Contact info for a saved contact, someone not saved, someone with only a privacy id, someone with no chat | Rows as "Contact info" lists; edit or Add to contacts; "Not in your contacts"; no number line and no Copy number; chat rows left out and Message makes the chat | Screenshot tests light and dark, 200 % text, right to left; view model test |
| AC-17 | About: has one, long, with a link, none, hidden, request failed, not connected, the answer arrives late; contact info stays open | Shown as plain text, 3 lines with "more"; no line for the others; appears when it arrives; asked once per opening; not stored | View model test on the fake core; Rust unit test of the fork command |
| AC-18 | Groups in common with 0, 1 and 4 shared groups, one archived, one locked, one left, one where the person is a member by privacy id | Header counts; archived and locked listed; left not listed; the privacy-id group listed; section gone at 0; tap opens the group | View model test |
| AC-19 | Notifications row unmuted, muted until a time, muted always; tap each; not connected | Values as listed; mute dialog; unmute dialog; connection words | View model test on the fake core |
| AC-20 | Block, unblock, list not known, not connected, refused, two Block taps, a block made on the phone; the composer and chat list "Draft:" rows during each | Dialog words; loading then the new row and snackbar; "Checking…" disabled; the two failure messages; one request sent; row follows the phone; composer and draft rows follow the list as today | View model tests on the fake core |
| AC-21 | A blocked person's conversation; Unblock from its line; a send refused as blocked | The line keeps spec 018's words with an Unblock button; unblock brings the composer back; the refused send's new words | UI test on the fake core |
| AC-22 | Clear and delete from contact info; the phone agrees | Item 17's dialogs; media row empties after clear; back to the list after delete | View model test on the fake core |
| AC-23 | Media, links and docs with each tab full, empty, over 500; months across a year; items arrive five times in a second; tap a photo, video, link and doc | Grid and rows as listed; empty words; the 500 footer; month headers with the year when earlier; one reload, position kept; viewer, link, document open; the row's count and "500+" | View model tests; screenshot tests; UI test |
| AC-24 | The bridge on sample data | Every new command reaches the core; each event maps, including the save result and the block list's state; `Debug` printing (the Rust way an event is written to a log) shows no id, name, number, About or path | Rust unit tests in `zapfast-ffi` (the bridge's crate) |
| AC-25 | Hands-on on the owner's phone (intent question 10) | Contact info, photos, About, media and groups in common on the test contact chat; New chat and Message a number on the owner's own number; save and rename only a number the owner names, with sync off and then on, name put back; block and unblock only a number the owner names, unblocked at the end; clear and delete only a test chat made for the run; each shows on the primary phone | Hands-on checklist |
| AC-26 | Logs during each action | No id, name, number, About, link, file name or path | Unit tests of `toString`s; logcat on the phone |
| AC-27 | Live updates: contacts arriving one at a time and 2,000 at once in New chat; a rename, new photo, mute change, new media and contact removal while contact info is open; Copy number; Message and Search; Starred | List merges in place at most once a second, scroll kept; contact info updates in place, a removed contact shown as not saved; "Number copied"; each opens its screen | View model tests on the fake core; UI test |
| AC-28 | Rotate New contact, New chat with a query, and Media, links and docs on its Links tab, scrolled; TalkBack on each new screen | Form, query, tab and scroll kept; every button reads its listed label; the check line is announced | UI test; TalkBack check on the phone |
| AC-29 | Two contacts with the same name; a person with a number and a privacy id; a 120-character name | Both listed, told apart by number; one row and one contact info; cut or wrapped as "Rules and edge cases" says | View model test; screenshot test |

## Concerns

- **DESIGN NewChat** shows About on each row; this spec shows the number (intent question 1). **DESIGN
  ContactInfo** shows Voice, Video, Disappearing, Lock chat and Export chat, which come with items 25, 23 and 27
  (intent question 3); draws the hero with initials, where this spec shows the photo; and draws a 4-tile media strip,
  where this spec draws a carousel of 10 (§15 row 27). It shows no About, Starred, groups in common, clear or delete,
  which this spec adds from PRD F-CON-3 and §11.4. **DESIGN ChatsFab and NewChat** include New group, which waits
  for item 22. **DESIGN MediaDocs** shows a select button that waits for item 11. **DESIGN NewContact** has no
  "Sync to phone" switch (intent question 6). The plan updates DESIGN §11's lines for these screens to match.
- **PRD F-CON-3** lists disappearing, export and lock in contact info; they come with their items (intent question
  3, owner's yes).
- **Spec 030** (item 15) owns the number check and the invite sheet. This spec opens them from new places and adds
  its own words around them ("Checking…", "Connect to WhatsApp to message a number", "Already in your contacts as
  …"); spec 030's own words are unchanged.
- **Spec 018's blocked line** gets an Unblock button and new words for a refused send (spec question 4).
- **The bridge's block-list event changes shape.** The composer (`ComposerRepository.writable`) and the chat list
  (`ChatsViewModel`'s "Draft:" rows) read it today; they move to the new shape with the same behaviour. The change is
  recorded in system review 10. The plan checks whether the core already reads the list on connect.
- **Core commands checked** against the fork's `android-core` branch at f3e6f0b (`src/backend.rs`): `FetchAvatar`,
  `SaveContact`, `FetchBlocklist`, `SetBlocked`, `ListChatShared` and the events `Avatar`, `Blocklist`,
  `ChatShared`, `ChatSharedChanged` exist. `MEDIA_LIST_LIMIT` (500) applies to each tab (`ChatMedia::collect`).
  The core has no command for another person's About and no save result event; both are the fork change.
- **One contact list.** New chat, item 15's share sheet and item 18's search all show contacts; the plan shares
  one contact list and one name match among them.
- **Overlaps** (2026-12-22): step 3a owns the conversation's top bar where the header tap goes; step 3b owns the
  chat list where the FAB sits and the shared transitions; item 15 owns the number check and its known-chats event,
  which this item extends with members; item 17 owns the mute, clear and delete dialogs; item 18 owns in-chat search
  and the Starred screen; item 20 opens New contact from a contact card; item 22 adds New group, group info and
  reuses Media, links and docs; item 28 owns the owner's own profile. None of their documents is edited here.

## Questions for the owner

1. **A blocked person's conversation.** While someone is blocked, the core refuses to send to them, but the
   conversation looks normal until a send fails. Replace the composer with "You blocked this contact." and an
   Unblock button, as WhatsApp does? Recommendation: yes; it is small and says why before you type.
   **Answer (owner, 2026-12-22):** yes. (The review found that spec 018 already shows this line; see question 4.)
2. **A number typed without "+".** In New chat's search and New contact's Phone, read a number without "+" as a
   number in your own country (your country code in front, one leading 0 dropped)? Recommendation: yes, so a local
   number works as you'd write it; with "+" it is read as typed.
   **Answer (owner, 2026-12-22):** yes.
3. **EGM review.** Run the EGM review on this spec before you accept it (installed for this session only)?
   Recommendation: run it, since this item blocks people and saves contacts on the real account.
   **Answer (owner, 2026-12-22):** run it.
4. **The blocked line already exists.** Question 1 said the conversation looks normal; in fact spec 018 already
   replaces the composer with "You blocked this contact." This item would only add an Unblock button to that line and
   change the refused-send words to "Unblock them to send." Keep it to that? Recommendation: yes.
   **Answer (owner, 2026-12-22):** yes.
5. **The save result.** Add a "saved or not saved" event to the same fork pull request as About, instead of reading
   the core's status text? Recommendation: yes; the fork pull request is made anyway, and the success text does not
   reach the app today.
   **Answer (owner, 2026-12-22):** yes.
6. **Sync to phone when editing.** Show the switch off when editing a contact, so a rename changes the phone's
   address book only when you turn it on? Recommendation: yes; on by default, a rename of a WhatsApp-only contact
   would add it to the phone.
   **Answer (owner, 2026-12-22):** yes.
7. **Your own contact info.** Leave it to item 28 (profile), so the "You" chat's header opens nothing for now?
   Showing your About needs a bridge change item 28 makes anyway. "Message yourself" in New chat stays.
   Recommendation: yes.
   **Answer (owner, 2026-12-22):** yes.

## Revisions

- 2026-12-22: the owner's three answers recorded (yes to each recommendation; the owner answered a short summary of
  the questions in the chat).
- 2026-12-22: EGM review fixes: slices renamed from parts; photo fetching as one sequence with a 4-request limit;
  number rule as the core's; owner's country from onboarding's list; sort and letter headers defined; Edit
  contact's names by the core's rule; contact info for a person with no chat; groups in common by number or privacy
  id; block-list readers named; media count rule; DESIGN deviations listed; core commands checked; 3 more
  acceptance criteria; questions 4 to 7 added.
- 2026-12-22: the owner's answers to questions 4 to 7 recorded (yes to each; the owner answered a short summary
  in the chat).
