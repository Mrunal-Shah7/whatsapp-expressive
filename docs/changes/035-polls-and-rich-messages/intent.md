# Intent: polls, locations, contact cards, interactive messages and view-once

**Status:** Accepted (owner, 2026-12-22)
**Triage:** [TR-062](../../triage.md) · **Raised by:** Owner · **Written:** 2026-12-22 by Claude, with the owner
**From:** [PRD §9.9](../../../PRD.md#99-polls-pol) F-POL-1, F-POL-2; [PRD §9.3](../../../PRD.md#93-conversation-reading-cnv)
F-CNV-11, F-CNV-13, F-CNV-15, F-CNV-16; [PRD §9.4](../../../PRD.md#94-composer-and-sending-cmp) F-CMP-7 (the
Location, Contact and Poll tiles), F-CMP-13; [TRD §7.11](../../../TRD.md#711-location-f-cmp-13-f-cnv-15); DESIGN §6
(Poll), §11 "ConvGroup" (the poll bubble), "AttachSheet", "CreatePoll", "SendLocation",
`screens/CreatePoll-*.png`, `screens/SendLocation-*.png`, `screens/ConvGroup-*.png`; triage TR-007 (map tiles)
**Build order:** 20

<!-- Status becomes: Accepted (owner, YYYY-MM-DD) | Rejected (owner, date): reason | Superseded by change NNN.
     Why and for whom. No solution design, no file names. -->

## Problem

Five kinds of message reach ZapFast today as grey placeholders: an icon and a word, "Poll", "Location",
"Contact", or the text of a business message without its buttons. Item 9 drew them that way on purpose
(change 016) until this item. So in a group the owner sees "Poll: Saturday plan?" and cannot see the options,
the counts or who voted, and cannot vote. A shared location shows no map and cannot be opened in a maps app. A
contact card shows the name but no number and no way to message or save the person. A business message with
quick replies, a list or a "Copy code" button shows only its text, so a one-time code from a bank or a shop has
to be read off the screen and typed. And ZapFast cannot send a poll, a location or a contact card at all: the
attach sheet (item 13) has only Gallery, Camera and Document.

The core already does most of the work. It decrypts and counts poll votes, knows who voted for what (unless the
poll hides names), creates polls (`CreatePoll`: a question of up to 255 characters, 2 to 12 different answers of up
to 100 characters, one or many answers), votes and unvotes (`VotePoll`) and asks the phone for votes it missed
(`RefreshPoll`). It sends the current location (`SendLocation`) and keeps the map picture that the sender's phone
attaches to a received location. It keeps a contact card's name and vCard, a business message's body, buttons,
list options, copy codes, link buttons and carousel cards, and answers a quick reply or a list choice
(`ReplyInteractive`). None of these cross the bridge yet: the bridge sends interactive messages as text only and
every other kind as a label (`rust/zapfast-ffi/src/messages.rs:87`, `:133-136`), and lists all of these commands as
not exposed (`rust/zapfast-ffi/src/map.rs:110-118`).

Three things the PRD asks for the core does not do as it stands:

- **View-once media can't be opened here.** WhatsApp delivers view-once photos, videos and voice notes only to the
  primary phone; a linked device gets a placeholder that never fills in (the core's `PhoneOnly`). F-CNV-13 ("opens
  once, under `FLAG_SECURE`, then shows as Opened") cannot be built on a linked device (question 1).
- **Sending a contact card.** The attach sheet's Contact tile (F-CMP-7) needs a send command the core does not
  have (question 2).
- **Live locations** arrive only as their first position: WhatsApp keeps the moving updates on the phone. The core
  marks such a card as having newer positions on the phone, and has no command to share a live location.

The PRD's words:

> **F-POL-1** (P0): Create poll: question, 2–12 options with drag-to-reorder, single/multiple answer toggle (core
> `CreatePoll`).
>
> **F-POL-2** (P0): Poll bubble: options with animated result bars, voter avatars, vote/unvote (core `VotePoll`),
> "View votes" sheet.
>
> **F-CNV-11** (P1): Interactive/business messages: buttons, lists, quick replies and copy-code buttons, as the core
> supports. Unsupported kinds show an "Open on your phone" chip.
>
> **F-CNV-13** (P1): View-once media opens once, under `FLAG_SECURE`, then shows as "Opened".
>
> **F-CNV-15** (P1): Location messages show a static map preview, and tapping opens the system maps app via a `geo:`
> intent.
>
> **F-CNV-16** (P1): Contact cards (vCard) show the name and number, with Message and Add contact actions.
>
> **F-CMP-13** (P1): Send location: current location via the platform location service, with a preview and
> confirmation (core `SendLocation`). Precise location permission is requested only at that moment.

## Proposed outcome

- **Polls.** A poll shows as a bubble with its question, each answer with a radio or tick, a result bar that grows
  to its share of the votes, the count and the faces of the first voters (DESIGN §6 Poll, ConvGroup). A tap votes,
  a second tap takes the vote back; a many-answer poll takes several. "View votes" opens a sheet with each answer
  and who chose it, newest first; a poll that hides voters shows counts only. When ZapFast missed some votes (it was
  linked after they were cast), the bubble says so and fetches them from the phone. A vote cast on the phone shows
  here without a refresh.
- **Create a poll.** The attach sheet gets a **Poll** tile that opens Create poll (DESIGN CreatePoll): a question,
  two to twelve answers with drag handles to reorder and a remove button, "Add option", the "Allow multiple
  answers" switch and "Send poll". The core's limits show as the owner types, so "Send poll" never fails on them.
- **Locations.** A received location shows the map picture its sender's phone attached, with the place name and
  address when it has them; a tap opens the phone's maps app at that spot. A location with no picture (one sent from
  ZapFast, or from a client that attaches none) shows ZapFast's own map card, drawn in its Material 3 Expressive design (question 4). A live location shows its first
  position, marked "Live location" with "See newer positions on your phone".
- **Send location.** The attach sheet gets a **Location** tile. The first tap asks for precise location, and only
  then (F-CMP-13). The Send location sheet (DESIGN SendLocation) shows the current spot on ZapFast's own map card
  with a marker, then "Send location". Nothing is sent before that tap.
- **Contact cards.** A contact card shows the name, the number and the avatar letter, with **Message** (opens or
  starts the chat with that number) and **Add contact** (question 3). A card holding several contacts shows the
  first name and "and 2 others", and opens a list.
- **Send a contact** (question 2). The attach sheet gets a **Contact** tile that picks a contact from the phone
  and sends it as a card.
- **Interactive and business messages.** Quick-reply buttons send their reply; a list button opens a sheet of its
  options and sends the one chosen; a "Copy code" button copies the code and says so; a link button opens its link
  (question 6); a carousel scrolls sideways through its cards, each with its picture and buttons. What the core
  cannot draw (forms, payments, catalogues, orders) shows the "Open on your phone" chip, as the placeholders do now.
- **View-once.** Stays as the labelled bubble with "Open on your phone" (question 1).

The owner would notice it the first time a family group runs a poll: they see the options, vote in ZapFast, and
watch the bars move as others vote.

## Affected users and systems

- **Users:** the owner, on the OnePlus Nord CE 4 and the Moto, reading and answering polls, locations, contact
  cards and business messages, and sending polls, locations and contacts.
- **Modules:** [03 Conversation](../../system-review/03-conversation-and-messaging.md) (the new bubbles, the View
  votes and list sheets, Create poll, Send location), [04 Media](../../system-review/04-media-voice-and-expressions.md)
  (the attach sheet's new tiles; card pictures in interactive messages, downloaded as item 12 does),
  [10 Platform](../../system-review/10-platform.md) (the bridge's new content, commands and events; the location
  permission; any fork change), and [08 Notifications and system](../../system-review/08-notifications-and-system.md)
  only for the `geo:` hand-off to the maps app.
- **Outside systems:** WhatsApp (votes, polls, locations, contact cards and quick replies are real messages on the
  real account); the phone's location service; the phone's maps app and contact picker. No map tiles are
  fetched (question 4).

## Constraints

- **Documents now, build later** (owner, 2026-12-22): only the intent, spec and plan are written now. Nothing is
  built in this environment. The build waits until the Material 3 Expressive overhaul is done (steps 2b, 3a, 3b),
  and happens in the owner's own Claude Code session.
- **Built on the overhaul.** Every screen here is in the conversation, which step 3a (TR-052, change 025, building)
  reworks: bubble shapes, press shapes, the slide-in of new messages, the reaction pop. The new bubbles, Create poll
  and Send location are built on 3a's bubble and top bar, so the plan has two parts, as items 13 to 18 do: part 1
  (bridge, data and core work, no screens) is written now; part 2 (the screens) is written after 3a merges. Step 3b
  (the chat list, TR-053, change 026) is not touched; the chat-list row already shows these kinds' labels. Step 2a's
  components (merged, change 023) and step 2b's colours (merged, change 024) are used as they are.
- **What items 11 to 18 already decided** (documents merged or open):
  - Item 13 (media send, change 028) owns the attach sheet and leaves Location, Contact and Poll to this item and
    Sticker to item 19. This item adds three tiles to item 13's sheet and changes nothing else in it. Sending
    view-once photos is item 13's.
  - Item 11 (message actions, change 022, spec in PR 74, not merged) owns long press and selection. Its forward rule
    leaves out polls, interactive messages and view-once; reply, star, pin, delete and message info work on these
    bubbles as on any other. This item adds no action to the selection bar.
  - Item 12 (media receive, change 019) left the pictures inside interactive cards as placeholders for this item;
    they download through item 12's path.
  - Item 15 (share and links, change 030) adds opening a chat by number; a contact card's **Message** reuses it.
  - Item 16 (notifications, change 031) and item 18 (search, change 033) already word these kinds ("Poll: …",
    "Location: …", "Contact: …"); this item keeps the core's labels so they still match.
  - Each adds bridge content, commands and events, as this item does: ordinary rebases, not design clashes.
- **Items written in parallel** (2026-12-22): item 19 (stickers and GIFs) adds the Sticker tile to the same sheet;
  item 21 (contacts and new chat) owns the contact list, New contact and contact info, which **Add contact** and the
  contact picker could reuse (questions 2 and 3). Neither edits this item's files; the later one built rebases.
- **Items not yet started that meet this one:** item 22 (groups) for polls in groups only as they already arrive;
  item 23 (privacy) for `FLAG_SECURE`, not needed if view-once stays a placeholder; item 28 (settings) for the proxy
  (F-SET-8) that map tiles go through.
- **Privacy.** Location is asked for only at the Location tile (F-CMP-13), never at start or in the background. The
  location is read once per sheet and kept nowhere but the message. No map tiles are fetched (question 4), so this item
  adds no new network traffic.
- **What must not change:** every other bubble as items 9 to 15 and the overhaul leave them; the attach sheet's
  existing tiles; the layering rules (TRD §6.2). The only new permission is precise location.
- Bundle any fork change into one fork pull request and move the core once (CLAUDE.md "Resources and disk").
- Poll text, vote choices, coordinates, vCards and codes never go into logs, fixtures, screenshots or commits (PRD
  F-SEC-8). Tests and screenshots use DESIGN §12 sample data only.
- **Hands-on checks are real.** A vote, a poll, a location, a contact card and a quick reply all reach real people,
  so they run only in chats the owner names for that run (CLAUDE.md "Safety"; question 9).

## Open questions

For the owner, in one message. Each has a recommendation.

1. **View-once on a linked device.** WhatsApp never delivers view-once media to linked devices, so F-CNV-13 cannot
   be built here. Keep the labelled bubble ("View once photo", "Open on your phone") and change F-CNV-13 in the PRD
   to say so, or drop it from the item? Recommendation: keep the bubble and change the PRD's words, on your yes, in
   this item's spec.
   **Answer (owner, 2026-12-22):** Yes: keep the bubble and change F-CNV-13's words in the spec.
2. **Sending a contact card.** The core has no command for it. Add one small fork change (send a vCard), with the
   contact picked through the phone's own contact picker (no contacts permission), or leave the Contact tile out
   for now? Recommendation: add it, in this item's one fork pull request from your computer.
   **Answer (owner, 2026-12-22):** Do the fork change (send a vCard), in this item's one fork pull request.
3. **"Add contact" on a received card.** Open the phone's own new-contact form, filled in (saves to the phone,
   needs no permission), or save it to your WhatsApp contacts through item 21's New contact? Recommendation: the
   phone's form now; item 21 can add the WhatsApp save to its own screen later.
   **Answer (owner, 2026-12-22):** Yes: the phone's own new-contact form.
4. **Map pictures for locations sent from ZapFast** and in the Send location sheet, which have no sender's picture.
   One OpenStreetMap tile with its attribution, cached (TRD §7.11, allowed by TR-007; it goes direct until item 28
   adds the proxy), or a plain card with the coordinates and no map? Recommendation: the tile.
   **Answer (owner, 2026-12-22):** Not the OpenStreetMap tile: ZapFast draws its own map card, following its Material 3 Expressive design. The spec says what the card shows and whether received locations keep their sender's picture.
5. **Precise location refused.** If you allow only approximate location, or none, should ZapFast send nothing and
   say why with a button to the phone's settings, or send the approximate spot? Recommendation: send nothing and
   say why.
   **Answer (owner, 2026-12-22):** Yes: send nothing and say why.
6. **Link buttons in business messages.** Open the link straight away, as links in text do, or show the address
   first with Open and Cancel? Recommendation: show the address first, because a button hides where it goes.
   **Answer (owner, 2026-12-22):** Yes: show the address first.
7. **"Allow multiple answers"** when creating a poll: on or off to start? Recommendation: on, as WhatsApp and the
   core start it.
   **Answer (owner, 2026-12-22):** Yes: on to start.
8. **Live locations.** Show the first position with "See newer positions on your phone", and leave sharing a live
   location out (the core cannot send one)? Recommendation: yes.
   **Answer (owner, 2026-12-22):** Yes.
9. **Hands-on checks.** Votes, polls, locations, contact cards and quick replies reach real people. Which chats may
   be used? Recommendation: your "You" chat and the contact chat already named for items 13 to 15; a poll in a group
   only in a group you name for that run; a quick reply only to a business you name.
   **Answer (owner, 2026-12-22):** Yes.

## Revisions

- 2026-12-22: accepted with the owner's nine answers; the map picture follows answer 4.
