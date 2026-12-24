# Spec: polls, locations, contact cards, interactive messages and view-once

**Status:** Accepted (owner, 2026-12-22)
**Triage:** [TR-062](../../triage.md) · **Intent:** [intent.md](intent.md) · **Written:** 2026-12-22
**From:** [build order](../../README.md#build-order) item 20; [PRD §9.9](../../../PRD.md#99-polls-pol) F-POL-1,
F-POL-2; [PRD §9.3](../../../PRD.md#93-conversation-reading-cnv) F-CNV-11, F-CNV-13, F-CNV-15, F-CNV-16;
[PRD §9.4](../../../PRD.md#94-composer-and-sending-cmp) F-CMP-7 (the Location, Contact and Poll tiles), F-CMP-13;
PRD §9.15 F-SEC-8; [TRD §7.11](../../../TRD.md#711-location-f-cmp-13-f-cnv-15); [DESIGN.md](../../design/DESIGN.md) §8
(Poll, Attach sheet), §11 "ConvGroup", "AttachSheet", "CreatePoll", "SendLocation", `screens/ConvGroup-*.png`,
`screens/CreatePoll-*.png`, `screens/SendLocation-*.png`
**Modules:** [03 Conversation and messaging](../../system-review/03-conversation-and-messaging.md),
[04 Media, voice and expressions](../../system-review/04-media-voice-and-expressions.md),
[08 Notifications and system](../../system-review/08-notifications-and-system.md),
[10 Platform](../../system-review/10-platform.md)
**EGM review:** spec 2026-12-22: 0 blocker, 15 major, 12 nit; 17 fixed, 3 contested, 2 escalated, 5 declined

<!-- Status becomes: Accepted (owner, YYYY-MM-DD) | Superseded by change NNN.
     EGM review becomes the result line written by the egm-gate skill, or: skipped (role, YYYY-MM-DD): reason.
     It must be one of those two before the status is Accepted.
     Behaviour as a user or caller sees it. How to build it belongs in plan.md. -->

## Summary

Polls show their answers, result bars and voters, and the owner can vote, take a vote back and create polls.
Locations show a map picture and open in the phone's maps app, contact cards show the number with Message and Add
contact, and business messages get working quick replies, lists, copy-code and link buttons and carousels. The
attach sheet gains Location, Contact and Poll tiles. ZapFast draws its own Material 3 Expressive map card where no
sender's picture exists, and fetches no map tiles. View-once media stays a labelled bubble.

## Words used here

- **From [spec 016](../016-conversation/spec.md#words-used-here) and [spec 019](../019-media-receive/spec.md#words-used-here),
  in short:** **the owner** is the one person who uses ZapFast; **the core** is the Rust WhatsApp engine ZapFast runs
  on, and **the fork** is the owner's copy of it; **the bridge** is the layer the app talks to the core through;
  **the fake core** stands in for the core in tests; **the primary phone** is the owner's phone with WhatsApp, which
  this device is linked to; **this device** is the Android phone ZapFast runs on. In this spec "the phone" alone
  always means the primary phone; Android's own screens on this device are named as Android's.
- **Build-order items** named here are rows of [the build order](../../README.md#build-order): item 11 message
  actions, item 12 media receive, item 13 media send (owns the attach sheet), item 15 share and links (opening a chat
  by number), item 16 message notifications, item 18 search and starred, item 19 emoji, stickers and GIFs (the
  Sticker tile), item 21 contacts and contact info (profile photos), item 22 groups, item 23 privacy, item 28
  Settings. **The overhaul** is [change 020](../020-expressive-overhaul/spec.md)'s steps; step 2b brings the owner's
  colour schemes and step 3a reworks the conversation. Shape names (Sunny, Cookie6, Cookie9) are DESIGN §5.3's.
- **A poll bubble, a location bubble, a contact bubble, an interactive bubble:** the bubbles this item draws for the
  core's poll, location and live location, contact card and interactive (business) message kinds.
- **The map card:** ZapFast's own drawn picture of a map, described under "The map card" (owner, intent question 4).
  It is a decoration, not a real map: it shows no real streets.
- **The sender's picture:** the small map image the sender's phone attaches to a location it sends.
- **The attach sheet:** item 13's sheet behind the composer's attach button.
- **Hidden-voter poll:** a poll whose sender chose not to show who voted; the core gives its counts but no names.
- **Limited poll:** a poll whose sender capped how many answers each person may choose (more than one, fewer than
  all).
- **The WhatsApp account a card names:** the `waid` entry a contact card may carry beside a number, which says that
  number's WhatsApp account. Phones add it; without it a card holds only phone numbers.
- **Live location:** a position the sender shares for a while as they move. A linked device gets its first
  position; the moving updates stay on the primary phone, and the core marks when newer ones are there.
- **Android's contact picker, new-contact form and a maps app:** the Android screens ZapFast hands over to.
- **Answer N, intent question N:** a question in [intent.md](intent.md#open-questions) and the owner's answer;
  **spec question N** is one at the end of this spec.
- **EGM:** the fresh-reader review of this spec run before the owner accepts it (SDLC-GUIDE §6.7).

## What will change

### The attach sheet (F-CMP-7)

Three tiles join item 13's sheet, in DESIGN AttachSheet's order and shapes, after Document and before item 19's
Sticker:

| Tile | Shape and colour | Icon | Opens |
|---|---|---|---|
| **Location** | Sunny, `primary` | `location_on` | Send location (below) |
| **Contact** | circle, `tertiary` | `person` | Android's contact picker (below) |
| **Poll** | Cookie6, `surfaceContainerHighest` | `ballot` | Create poll (below) |

The tiles show wherever the attach sheet does. Nothing else in the sheet changes.

### Poll bubble (F-POL-2)

As DESIGN §8 Poll and §11 ConvGroup draw it, in a group or a one-to-one chat:

- The sender's name (in groups, as for any bubble), the question in `titleMedium`, then **"Select one"** when one
  answer may be chosen, **"Select up to 2"** (the cap) in a limited poll, or **"Select one or more"** otherwise.
- One row per answer, in the order the sender gave: a 20 dp radio (one answer) or check (more), the answer text, the
  vote count at the end, and under it a 6 dp result bar (`primary` on `surfaceContainerHighest`) whose length is that
  answer's share of the most-voted answer's count. Bars grow and shrink with a short animation when counts change.
  The owner's own choices show filled.
- Beside each count, up to three small round faces of that answer's most recent voters, overlapping, with initials
  until item 21's profile photos exist. A poll that hides voters shows no faces.
- Under the rows: **"View votes"** (a text button) and the time and ticks.
- Long text wraps; a question or answer is never cut.

**Voting.**

- A tap on an answer changes the owner's choices as the core's rule does: a tap on a chosen answer takes it back; in
  a one-answer poll a tap on another answer moves the vote; in a poll that limits choices, a tap past the limit does
  nothing and the line under the question shakes once. The new set of choices is sent at once (`VotePoll`, the
  complete set; an empty set takes the vote back).
- While a vote is being sent the rows are not tappable and the line under the question reads **"Sending vote…"**.
- A failed vote puts the choices back as they were and shows the snackbar **"Couldn't send your vote. Try again."**
- When ZapFast is not connected the rows are not tappable and the line reads **"Connect to WhatsApp to vote"**.
  When the core has no key for this poll (it was created before this device was linked and the primary phone has not
  shared it), the line reads **"You can vote on this poll on your phone"** and the rows are not tappable.
- In a chat ZapFast cannot send to, the rows are not tappable and the line reads **"You can't send messages to this
  chat"** (Rules).
- Votes cast anywhere (on the primary phone, by others) update the bubble as they arrive.

**Earlier votes.**

- When the core says votes may be missing (this device was linked after some were cast), the line under "View votes"
  reads **"Earlier votes may be missing"**, and ZapFast asks the primary phone for them (`RefreshPoll`) the first
  time the bubble comes on screen in a session. While it waits: **"Loading earlier votes from your phone…"**. If the
  primary phone does not answer: **"Couldn't load earlier votes. Tap to try again."**, which asks again on a tap.
  When the history is complete the line goes away.

**View votes.** A tap on "View votes" opens a sheet titled with the question:

- Each answer as a heading with its count (**"1 vote"**, **"3 votes"**), then its voters, newest first: face,
  name (the owner shows as **"You"**) and the time they voted, in the chat list's time words.
- An answer with no votes shows **"No votes"**.
- A poll that hides voters shows the counts only, with **"This poll doesn't show who voted."**
- While earlier votes may be missing, the sheet starts with **"Earlier votes may be missing. Results update as they
  arrive."**
- The sheet updates live. If the poll's message is deleted while it is open, it closes.

### Create poll (F-POL-1)

The Poll tile opens Create poll as a full screen (DESIGN CreatePoll, `screens/CreatePoll-*.png`):

- Top bar: Close and **"Create poll"**.
- **"Question"** field (radius 20, 72 dp tall), focused with the keyboard up.
- **"Options"**, then one field per answer, each with a drag handle and a remove button (×), and an outlined empty
  field at the end labelled **"Add option"**. Typing in the empty field makes it an answer and adds a new empty field
  under it, up to 12 answers; at 12 there is no empty field. The **"+ Add option"** text button moves focus to the
  empty field and is hidden at 12. Dragging a handle reorders the answers. Remove is hidden while only two answers
  have text.
- **"Allow multiple answers"** switch row with **"People can pick more than one"**, **on** to start (answer 7).
- **"Send poll"** button with the filled send icon, at the bottom, above the keyboard.

The core's limits show as the owner types, so the core does not refuse "Send poll" for them. Lengths are counted
as the core counts them, one per Unicode character:

- The question is 1 to 255 characters, ignoring spaces at either end; a counter shows from 225 characters, and
  typing stops at 255.
- Each answer is up to 100 characters; a counter shows from 90, and typing stops at 100.
- Answers must differ, ignoring spaces at either end; a repeated answer shows **"Each answer must be different."**
  under it. ZapFast also treats answers that differ only in letter case as repeats (the core compares them exactly).
- "Send poll" is enabled only with a question, at least two answers with text and no repeats. Empty fields are left
  out of the poll.

Sending:

- A tap on "Send poll" sends `CreatePoll`. While it is sent the button shows a progress indicator and the screen
  takes no input. When the core says it was sent, the screen closes and the poll shows in the chat, scrolled into
  view.
- If the core refuses it, the screen stays with everything typed, and a snackbar shows the core's words (for
  example **"Add 2–12 answers, each with 1–100 characters."**) or **"Couldn't send the poll. Try again."** when the
  core gives none.
- Close or back with anything typed asks **"Discard this poll?"** with **"Discard"** and **"Keep editing"**; with
  nothing typed it just closes.

### Location bubble (F-CNV-15)

- **With the sender's picture** (most locations from phones): the picture fills the top of the bubble with a 20 dp
  radius, as wide as a photo bubble and cropped to 16:9 from its centre (spec question 1).
- **Without one** (sent from ZapFast or another linked device, or a picture that could not be read): the map card at the
  same size, with a `location_on` marker in its centre.
- Under the picture: the place name in `titleSmall` and the address in `bodySmall` when the sender gave them; with
  neither, the coordinates as **"23.02250° N, 72.57140° E"** (five decimals, N or S and E or W). Then the time and
  ticks.
- **A tap** opens a maps app on this device at that spot (`geo:lat,lng?q=lat,lng(name)`, the name left out when there is
  none). When no app can open it, a dialog shows the coordinates with **"Copy"** and **"Close"**; Copy copies them as
  **"23.0225, 72.5714"** (four decimals) with the same copy helper as spec 007's link code, and says **"Coordinates
  copied"** where Android does not show its own notice.
- **Live location** (answer 8): the same bubble with a **"Live location"** label and a small `my_location` icon above
  the picture; under it **"Updated 12:20"** (the chat list's time words) and, when the primary phone has newer
  positions, **"See newer positions on your phone"**. Once it has ended: **"Live location ended"**. A tap opens the
  maps app at the first position shown. A live location the core has no position for keeps today's **"Live
  location"** bubble with **"Open on your phone"**. ZapFast cannot share a live location.

### The map card (answer 4)

ZapFast's own picture of a map, drawn on this device from the theme. Its look (shape, roads, blocks, marker and
colours) is DESIGN §11 SendLocation's map card; this spec sets only its rules:

- Nothing is fetched or stored for it; there is no map data and so no attribution line.
- The pattern is the same for every location: it does not try to look like the real place.
- It follows light and dark and the owner's colour scheme (steps 2b and 3a).
- The marker is `person_pin` in the Send location sheet and `location_on` in a bubble.

### Send location (F-CMP-13)

The Location tile:

1. **Permission, only now.** If ZapFast does not have precise location, Android's own dialog asks for it (with
   approximate as Android's alternative). Nothing about location is asked at start or anywhere else.
2. **If precise location is refused** (answer 5), nothing is sent and a dialog says why:
   - approximate only: **"ZapFast sends only your precise location, and you allowed approximate location. Nothing
     was sent."**
   - refused: **"ZapFast needs location permission to send where you are. Nothing was sent."**
   - with **"Open settings"** (ZapFast's page in Android settings) and **"Cancel"**.
3. **If the phone's location is off:** **"Your phone's location is off. Nothing was sent."** with **"Turn on"**
   (Android's location settings) and **"Cancel"**.
4. Otherwise the **Send location** sheet opens (DESIGN SendLocation): title **"Send location"**, the map card
   (250 dp tall) with the `person_pin` marker, then the current-location row (a `primaryContainer` circle with
   `my_location`): **"Current location"** and, under it, **"Accurate to 12 m"** (rounded to whole metres), then the
   full-width **"Send location"** button with the send icon.
   - While ZapFast reads the position (one reading from Android's own location service, no Google services): the
     row reads **"Finding your location…"** and the button is disabled. A reading up to two minutes old is used at
     once.
   - After 30 seconds with no reading: **"Couldn't find your location."** with **"Try again"** in the row; the button
     stays disabled.
   - No place name is looked up (spec question 2).
5. A tap on **"Send location"** sends `SendLocation` with the coordinates and closes the sheet. The location bubble
   shows in the chat with the map card, sending and failing as any message does. Dragging the sheet down or back
   sends nothing.

The position is read once per sheet. It is not kept, cached or logged anywhere but in the sent message.

### Contact bubble (F-CNV-16)

Received cards are read by the core (The core, item 2); the bubble shows the contacts it gives.

- **One contact:** a round avatar with the name's initials (the person's profile photo once item 21 shows them),
  the name in `titleMedium` and the number under it in `bodyMedium`, formatted as the chat list formats numbers. The
  number shown is the WhatsApp account the card names when it names one, so Message never reaches someone other than
  the number shown. A divider, then two text buttons:
  - **"Message"**: opens the chat with that WhatsApp account, or starts one through item 15's open-chat-by-number
    path. Shown only when the card names a WhatsApp account or a number in international form. If the number is not
    on WhatsApp: **"This number isn't on WhatsApp."**
  - **"Add contact"** (answer 3): opens Android's new-contact form filled with the name (first and last when the
    card has them) and every number on the card. ZapFast saves nothing itself and needs no contacts permission.
- **Several contacts in one card:** up to three overlapping avatars, the first name and **"and 2 others"** (or
  **"and 1 other"**), and one button **"View all"** that opens a sheet listing each contact as a one-contact row with
  its own Message and Add contact.
- **A card with no number:** the name and **"No phone number"**; Add contact still opens the form with the name.
- A tap elsewhere on the bubble does what Message does, or nothing when Message is hidden.

### Send a contact (answer 2)

1. The Contact tile opens Android's contact picker. ZapFast reads only the one contact picked, through the access
   Android gives for that pick, and asks for no contacts permission. The sheet lists each number Android gives for
   that pick; when it gives only one, the sheet shows that one.
2. A **"Send contact"** sheet shows the avatar, the name, and each of the contact's phone numbers with a check box,
   all checked. **"Send"** is enabled while at least one is checked.
3. A contact with no phone number shows **"This contact has no phone number to send."** and sends nothing.
4. **"Send"** builds a card with the name and the checked numbers only (no email, address, photo or notes), and
   sends it with the fork's new send-contact command. The core checks each number and, for each one on WhatsApp,
   adds the WhatsApp account to the card, so the person who gets it sees Message; a number the core cannot check is
   sent without it. ZapFast itself makes no number check here. The bubble shows in the chat at once, sending and
   failing as any message does.

### Interactive and business messages (F-CNV-11)

The interactive bubble shows the message's text, its picture when it has one (downloaded as item 12 downloads
photos, the small preview shown until then), and its buttons as full-width tonal buttons under the text, one per row:

- **Quick reply:** a tap sends that reply (`ReplyInteractive`). While it is sent, all the message's buttons are
  disabled and the tapped one shows **"Sending reply…"**. Once sent, the reply shows in the chat as the core stores
  it.
- **List:** a tap opens a sheet titled with the button's label, listing its options under their section titles,
  each with its title and description, as single-choice rows, and **"Send"**. Send sends the chosen option and closes
  the sheet.
- **Copy code:** a tap copies the code to the clipboard, marked as sensitive so Android hides it in its clipboard
  preview, and shows **"Code copied"** where Android does not show its own notice. Copying works offline.
- **Link** (answer 6): a tap opens a dialog **"Open this link?"** with the full address (scheme and host in bold,
  never cut; the host is read from the address itself and shown in its plain ASCII form, so `user@` before it or
  look-alike letters cannot pose as another site) and **"Open"** and **"Cancel"**. Open hands the link to the browser
  on this device. Only `http` and `https`
  links show as buttons; the core drops others.
- **A button the core cannot act on:** shown disabled, with **"Works on your phone"** under it.
- **Carousel:** the cards scroll sideways, one card wide with the next peeking in, each with its own picture, text
  and buttons. Copy-code and link buttons work on every card. Quick-reply and list buttons inside a carousel card
  show as buttons the core cannot act on, because WhatsApp's library cannot send that reply yet.
- **Messages the core gives no buttons for** (forms, payments, catalogues, orders): the **"Open on your phone"**
  chip, as the placeholder shows today.

Reply and list buttons work only when they can: when ZapFast is connected, the chat can be sent to, the message is
not the owner's own and has not been edited, and no reply to it is being sent. Otherwise they are disabled with one
line under the buttons: **"Connect to WhatsApp to reply"**, **"You can't send messages to this chat"**, or nothing for
the owner's own messages. Copy and link buttons always work.

### View-once (F-CNV-13, answer 1)

Unchanged from today: the labelled bubble (**"View once photo"**, **"View once video"** or **"View once voice
message"**) with **"Open on your phone"**. WhatsApp never delivers view-once media to linked devices. F-CNV-13's
words change to say so (spec question 3), and F-SEC-7 no longer names view-once viewing (EGM, 2026-12-22).

### Chat list, notifications and search

Unchanged: the core's labels for these kinds ("Poll: …", "Location", "Live location", "Contact: …", the business
text) stay as items 16 and 18 use them, for sent, pending and received messages alike. A poll vote by someone else
does not raise a notification, as WhatsApp does
not.

### The core (one fork pull request, answer 2)

The fork change, in full (the owner's yes to the review's two fork questions, 2026-12-22):

1. A **send-contact** command: the chat, the display name, the contact's numbers and an optional quoted message.
   The core checks each number with its own WhatsApp number check, writes the contact card (adding the WhatsApp
   account for each number on WhatsApp), sends it and stores the sent message as a contact message, pending until
   sent, exactly as sending a location does today, including the refusal when offline or when the chat cannot be
   sent to. It refuses an empty name or no numbers.
2. **Reading received cards:** the card reader the core's desktop app uses today (folded lines, `item1.` prefixes,
   `TYPE` and `PREF` on numbers, the WhatsApp account) moves out of the desktop code into the core, reads every card
   in a message (a message can hold several), and the read contacts (name, numbers, WhatsApp account for each)
   cross the bridge with the contact message. ZapFast does not read card text itself.

Nothing else in the core changes. The other commands and events this item uses exist today and cross the bridge
with this item: create a poll and its result, vote and its result, refresh a poll's votes, send a location, reply to
an interactive message and its sending state, and the poll, location, live location, contact, interactive and
phone-only message contents in full (poll state, card buttons and options, carousel cards, card pictures).

## What will not change

- **Every other bubble** as items 9 to 15 and step 3a leave them, and the attach sheet's existing tiles.
- **Long press and selection** stay item 11's. This item adds no action to the selection bar; reply, star, pin,
  delete and message info work on these bubbles as on others.
- **No map tiles or other new network traffic**: nothing is fetched for a map, and no place name is looked up. TRD
  §7.11's OpenStreetMap tile and its proxy rule no longer apply (spec question 3).
- **No contacts permission.** Picking and adding contacts go through Android's own screens.
- **The only new permission** is precise location, asked at the Location tile.
- **View-once and live-location sharing** are not built (answers 1 and 8).
- **Locked chats** (item 23) and **groups** (item 22): polls in groups work as they arrive; creating a group is
  item 22's.

## Rules and edge cases

- **Polls in chats ZapFast cannot send to** (announcement groups where only admins send, left groups): the bubble
  shows, voting is disabled with **"You can't send messages to this chat"**, and the attach sheet is not shown.
- **A poll from the owner's own phone:** counts and the owner's choice show as any poll; the owner can vote here too.
- **A poll whose message is deleted for everyone:** shows as deleted, as any message (item 11).
- **Votes arriving while a vote is being sent:** the bubble shows the core's latest counts when the send ends.
- **Ties and zero votes:** bars are measured against the highest count; with no votes all bars are empty.
- **Polls with exactly 12 answers or very long answers:** every row wraps; the bubble grows as tall as needed.
- **Right-to-left and accented text** in questions, answers, names and card text show as written; counts use the
  owner's number format.
- **Coordinates:** a location at 0,0 or beyond ±90/±180 still shows and opens as given; the core passes what it got.
- **Contact cards:** read by the core (The core, item 2), the preferred number first; a number with fewer than
  seven digits is ignored; a received card over 64 KB is not read and shows as **"Contact card"** with **"Open on
  your phone"**.
- **Copy-code text** is copied exactly, with no added spaces.
- **Offline:** polls show their last counts; voting, quick replies and lists are disabled as above. Send location
  and Send contact are refused when offline, as sending a location is today: nothing is queued, the bubble does not
  stay, and the snackbar says **"Not connected. Nothing was sent."** (Texts differ: they wait in the
  core's outbox.)
- **No answer from the core:** a vote, quick reply, list choice or votes refresh with no result within the plan's
  time limit fails as a refused send does, with its own failure line above.
- **Existing messages:** every poll, location, contact and interactive message already in the archive shows in the
  new bubbles; nothing is migrated.
- **Privacy (F-SEC-8):** poll text, vote choices, coordinates, vCards, numbers and codes never go into logs,
  fixtures, screenshots or commits. Tests and screenshots use DESIGN §12 sample data only.

## Alternatives considered

- **OpenStreetMap tiles** (TRD §7.11 as written): a real map, but a new network call to a third party for every
  location shown, a cache, an attribution rule and a dependency on item 28's proxy. The owner chose ZapFast's own
  drawn card (answer 4).
- **A real map drawn from offline map data:** megabytes of data per region on the phone, for a picture the sender's
  phone already supplies for most received locations.
- **Looking up the place name** for Send location (Android's geocoder): it sends the coordinates to the phone's
  geocoding service, usually Google's, and fails on phones without one (spec question 2).
- **Sending the approximate location** when precise is refused: the recipient could not tell it was approximate
  (answer 5).
- **Saving contacts into WhatsApp** from a card through item 21's New contact: left to item 21 (answer 3).
- **Opening link buttons at once:** a button hides where it goes (answer 6).
- **Leaving the Contact tile out** until the core could send a card: the owner chose the fork change (answer 2).
- **Checking a contact's numbers in ZapFast** (item 15's check, one number at a time) or **not at all** (only `+`
  numbers named): the owner chose the core's check inside send-contact (EGM, 2026-12-22).
- **A second card reader in ZapFast:** two readers of one format would drift; the owner chose the core's
  (EGM, 2026-12-22).

## Risks and limits

- **The map card is not a map.** Someone could take its roads for real ones. Limited by the same fixed pattern for
  every location, the coordinates or place name under it, and a tap that opens a real maps app.
- **Look-alike links** in business messages: the dialog shows the real host in plain ASCII before anything opens.
- **Contact cards come from anyone:** the core reads them with a size limit, and Message opens only the account or
  international number the card names.
- **No maps app installed** (some custom ROMs): handled by the Copy coordinates dialog.
- **Location on phones without Google services:** Android's own location service can be slow to get a first fix
  indoors; the 30-second limit and Try again cover it.
- **Votes and quick replies reach real people.** Hands-on checks run only in chats the owner names (answer 9): the
  "You" chat and the contact chat already named for items 13 to 15; a group poll only in a group named for that run;
  a quick reply only to a business named for that run.
- **Earlier votes depend on the primary phone** being online; the bubble says when they may be missing.
- **The fork change** (send-contact and the card reader) rebuilds the core in CI once; both are in this item's one
  fork pull request.

## Acceptance criteria

| ID | When | Then | Checked by |
|---|---|---|---|
| AC-1 | The attach sheet opens, in light and dark | Location, Contact and Poll tiles show after Document, in DESIGN's shapes and colours, before Sticker | Screenshot tests |
| AC-2 | A one-answer and a many-answer poll with votes and hidden-voter polls (sample data) | Question, "Select one"/"Select one or more", radios or checks, counts, bars against the top count, up to three faces, "View votes"; hidden polls show no faces; matches DESIGN ConvGroup in light and dark | Screenshot tests; view model test |
| AC-3 | Tapping answers in one-answer, many-answer and limited polls | The choice sets follow the core's rule; the complete set is sent; a tap on the only chosen answer sends an empty set; a tap past the limit sends nothing | View model test on the fake core |
| AC-4 | A vote is sending, fails, ZapFast is offline, the poll has no key, or the chat cannot be sent to | "Sending vote…" and rows disabled; choices restored and the snackbar; "Connect to WhatsApp to vote"; "You can vote on this poll on your phone"; "You can't send messages to this chat" | View model test |
| AC-5 | A poll with missing votes comes on screen; the phone answers; it does not | One refresh request per poll per session; "Loading earlier votes from your phone…", then the line goes; "Couldn't load earlier votes. Tap to try again." asks again | View model test on the fake core |
| AC-6 | View votes on a named and a hidden poll; the poll is deleted while open | Per-answer counts and voters newest first with "You" and "No votes"; counts only with the hidden line; the sheet closes | UI test on the fake core |
| AC-7 | Create poll: typing question and answers, 12 answers, repeats, reordering, removing | Counters at 225 and 90, limits at 255 and 100, no empty field at 12, "Each answer must be different.", order follows the drag, remove hidden at two; switch on to start | UI test; view model test |
| AC-8 | Send poll succeeds, is refused, and Close with text | Sends the draft in screen order with empty fields left out; closes on success; stays with the core's words on refusal; "Discard this poll?" | View model test on the fake core |
| AC-9 | A location with the sender's picture, with name and address, and one without picture or name | Picture cropped 16:9; name and address; the map card with `location_on` and the coordinates in the stated format | Screenshot tests |
| AC-10 | Tapping a location, with and without a maps app | A `geo:` intent with the coordinates and name; without an app, the dialog and Copy | Instrumented test |
| AC-11 | A live location, with newer positions on the phone, and ended | "Live location", "Updated …", "See newer positions on your phone"; "Live location ended" | Screenshot tests |
| AC-12 | The Location tile without permission: granted precise, granted approximate, refused; phone location off | Android's dialog only now; the sheet; "…you allowed approximate location. Nothing was sent." and "ZapFast needs location permission… Nothing was sent." with Open settings; "Your phone's location is off. Nothing was sent." with Turn on | Instrumented test with a fake location service |
| AC-13 | The Send location sheet: a fresh reading, an old one, none in 30 s, then Send or dismiss | "Accurate to N m"; "Finding your location…" with Send disabled; "Couldn't find your location." with Try again; Send sends the coordinates once; dismiss sends nothing | View model test with a fake location service |
| AC-14 | Contact cards: one with a WhatsApp account, a local number only, no number, several contacts | Name, number of the account, Message and Add contact; Message hidden; "No phone number"; "and 2 others" with View all | Screenshot tests on the fake core's read contacts |
| AC-15 | Message and Add contact on a card | Opens or starts the chat through item 15's path, or "This number isn't on WhatsApp."; the phone's new-contact form filled with the name and numbers | Instrumented test on the fake core |
| AC-16 | The Contact tile: a contact with two numbers, one unchecked, and one with none | The picker; the sheet with both checked; send-contact gets the name and the checked number only; "This contact has no phone number to send." | Instrumented test on the fake core |
| AC-17 | Interactive messages: quick replies, a list, copy code, a link, an unavailable button, a carousel, a form | Each as described: reply sent with "Sending reply…"; the list sheet sends the chosen option; "Code copied" and a sensitive clip; the link dialog; "Works on your phone"; sideways cards whose copy-code and link buttons work and whose reply buttons show "Works on your phone"; "Open on your phone" | UI test on the fake core; screenshot tests |
| AC-18 | Reply buttons while offline, in a read-only chat, on the owner's own or an edited message | Disabled with the matching line; copy and link still work | View model test |
| AC-19 | A view-once photo, video and voice message | The labelled bubble with "Open on your phone", unchanged | Existing screenshot tests |
| AC-20 | The fork's send-contact command with numbers on and off WhatsApp, offline, an empty name, no numbers | The card names the WhatsApp account only for numbers on WhatsApp; a pending contact message is stored; refused offline as a location is; refused for the bad inputs; the card it writes reads back the same | Fork tests |
| AC-21 | Logs while every flow above runs | No poll text, choices, coordinates, numbers, vCards or codes | Log check in the instrumented tests |
| AC-23 | The core reads received cards: several contacts, `item1.` and folded lines, `PREF`, a six-digit number, a 70 KB card | Every contact read, the preferred number first, the short number left out; the big card not read and shown as "Contact card" with "Open on your phone" | Fork tests; screenshot test |
| AC-24 | A tap on a contact bubble with and without Message; a vote by someone else arrives | Does what Message does, or nothing; no notification | UI test; notification test on the fake core |
| AC-25 | Send location or Send contact while offline; a vote, quick reply or refresh gets no result | Refused with "Not connected. Nothing was sent." and no bubble left; each fails with its own failure line after the time limit | View model test on the fake core |
| AC-26 | A link button to `https://user@example.com`, a look-alike host and a long address | The dialog shows the real host in plain ASCII in bold, never cut | UI test |
| AC-22 | Hands-on, in the chats the owner names (answer 9) | A poll created, voted and unvoted; a location sent and opened; a contact sent and its card's Message and Add contact used; a quick reply where a named business offers one | Owner's checklist |

## Concerns

- **Built on step 3a.** Every screen here is in the conversation, which step 3a reworks. The plan's part 2 (screens)
  is written after 3a merges, as for items 13 to 18.
- **TRD §7.11 and the PRD's principle 2, F-CNV-13, F-CNV-15 and F-CMP-13 change** (answers 1 and 4): made in this
  spec's pull request on the owner's yes to spec question 3 (PRD 1.0.7, TRD 1.0.9, DESIGN SendLocation). TRD
  §12.3's network line loses its map-tile half.
- **Item 21's own fork change** (a contact's About) is separate. If items 20 and 21 are built together, the two fork
  changes can go in one fork pull request, as CLAUDE.md's "Bundle core changes" rule prefers; the plan notes it.
- **Profile photos** in poll faces and contact cards come from item 21; until it is built they are initials.
- **No mock yet** for the location and contact bubbles, Send contact, View votes, the interactive bubble, its list
  sheet and carousel, and the link dialog; they follow DESIGN's bubbles and sheets, and plan part 2 notes them.
- **Carried to plan part 1** from the review (how to build, not behaviour): the clipboard's sensitive mark needs
  Android 13 and later (older versions show the snackbar); approximate location is declared with precise; the
  card version and escaping the core writes; the contact-picker query and a check of it on both phones; the time
  limit for votes, replies and refreshes.
- **PRD F-SEC-7** (view-once viewing under `FLAG_SECURE`) is also edited in this pull request (EGM, 2026-12-22).

## Questions for the owner

1. **Received locations with a sender's picture.** Show the sender's picture (a real map of the place, already on
   the device, no network), or always ZapFast's map card so every location looks the same? Recommendation: the
   sender's picture when there is one, and the map card otherwise.
   **Answer (owner, 2026-12-22):** yes: the sender's picture, and the map card when there is none.
2. **No place name in Send location.** Naming the place ("North Trailhead Lot" in the mock) needs Android's
   geocoder, which sends the coordinates to the phone's geocoding service (usually Google's) and does not work on
   phones without one. Show only "Current location" and the accuracy? Recommendation: yes, no lookup.
   **Answer (owner, 2026-12-22):** yes: "Current location" and the accuracy only, no lookup.
3. **The document edits that follow answers 1 and 4.** On your yes they go in with this spec:
   - PRD F-CNV-13: "View-once media is delivered by WhatsApp only to the primary phone. ZapFast shows a labelled
     bubble with 'Open on your phone' (change 035)."
   - PRD F-CNV-15 and F-CMP-13: "static map preview" becomes "the sender's map picture, or ZapFast's own drawn map
     card"; F-CMP-13 adds "If precise location is refused, nothing is sent."
   - TRD §7.11: the OpenStreetMap tile, its cache and proxy rule are replaced by the drawn map card, with no network
     call; TRD §12.3's network line keeps only GIF previews.
   - DESIGN SendLocation: "OSM tile or styled card per TRD §7.11" becomes the drawn map card, and the attribution is
     dropped.
   - PRD §5 principle 2: OpenStreetMap tiles leave the list of what may leave the device.
   Recommendation: yes, with PRD 1.0.7 and the next TRD version.
   **Answer (owner, 2026-12-22):** yes: made in this spec's pull request (PRD 1.0.7, TRD 1.0.9, DESIGN SendLocation).
4. **EGM review of this spec** (CLAUDE.md, the cycle, step 4): install the EGM add-on for this thread session and
   run it here, run it in your own session, or skip it? Recommendation: install it here for this session; it needs
   your yes to install.
   **Answer (owner, 2026-12-22):** yes: install it for this thread session and run it here.

## Revisions

- 2026-12-22: the owner's yes to the four spec questions; the PRD, TRD and DESIGN edits of question 3 made (PRD
  principle 2 added to them, as it named the tiles too).
- 2026-12-22: EGM review (stages 5 to 8). The owner said yes to its two fork questions: the core checks contact
  numbers inside send-contact, and the core's card reader is reused for received cards. Fixes made: offline sends
  refused, the poll rules as the core has them, the map card's look moved to DESIGN, new terms, ACs 23 to 26, a
  no-answer rule, look-alike links, alternatives, risks, and build detail carried to plan part 1. The intent's
  "first voters" reads as most recent voters here.
- 2026-12-22: plan part 1 found that the core cannot send a reply from inside a carousel card. With the owner's yes
  (plan question 1), carousel reply buttons show "Works on your phone"; copy-code and link buttons still work.
