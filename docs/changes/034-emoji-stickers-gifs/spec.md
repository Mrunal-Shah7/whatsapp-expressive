# Spec: emoji, stickers and GIFs

**Status:** Accepted (owner, 2026-12-22)
**Triage:** [TR-061](../../triage.md) · **Intent:** [intent.md](intent.md) · **Written:** 2026-12-22
**From:** [build order](../../README.md#build-order) item 19 · [PRD §9.8](../../../PRD.md#98-emoji-stickers-and-gifs-stk) F-STK-1 to F-STK-6 · [PRD §9.6](../../../PRD.md#96-media-photos-videos-documents-med) F-MED-8, F-MED-10 · [PRD §9.4](../../../PRD.md#94-composer-and-sending-cmp) the part of F-CMP-12 left to this item · [PRD §9.5](../../../PRD.md#95-message-actions-act) the "+" of F-ACT-1 · [PRD §9.15](../../../PRD.md#915-privacy-and-security-sec) F-SEC-8 · [TRD §7.6](../../../TRD.md#76-stickers-gifs-emoji), TRD T-09, TRD TR-7 · [DESIGN.md](../../design/DESIGN.md) §8 (quick reaction bar, expression panel), §11 "EmojiPanel", "StickerPanel", "GifPanel", §12, §13, `screens/EmojiPanel-*.png`, `screens/StickerPanel-*.png`, `screens/GifPanel-*.png`
**Modules:** [04 Media, voice and expressions](../../system-review/04-media-voice-and-expressions.md), [03 Conversation and messaging](../../system-review/03-conversation-and-messaging.md), [08 Notifications and system](../../system-review/08-notifications-and-system.md), [09 Settings, privacy and security](../../system-review/09-settings-privacy-and-security.md), [10 Platform](../../system-review/10-platform.md)
**EGM review:** spec 2026-12-22: 1 blocker, 17 major, 27 nit; 38 fixed, 4 contested, 0 escalated, 3 declined

<!-- Status becomes: Accepted (owner, YYYY-MM-DD) | Superseded by change NNN.
     EGM review becomes the result line written by the egm-gate skill, or: skipped (role, YYYY-MM-DD): reason.
     It must be one of those two before the status is Accepted.
     Behaviour as a user or caller sees it. How to build it belongs in plan.md. -->

## Summary

An emoji button in the composer opens a panel in place of the keyboard, with Emoji, GIFs and Stickers tabs: emoji
go into the message, and a sticker or a GIF is sent at the tap. Stickers show in the conversation as stickers, can be
kept in favorites, come in packs that can be imported, viewed, deleted and put in order, and can be made from a
photo. Keyboard GIFs and stickers, the quick reaction bar's "+", round videos and motion photos come with it.

## Words used here

- **From [spec 016](../016-conversation/spec.md#words-used-here) and
  [spec 019](../019-media-receive/spec.md#words-used-here), in short:** **the owner** is the one person who uses
  ZapFast; **the core** is the Rust WhatsApp engine ZapFast runs on, taken from a desktop app (**the desktop app**),
  and **the fork** is the owner's copy of it; **the bridge** is the layer the app talks to the core through; **the
  fake core** stands in for the core in tests. **The composer** and its pill are spec 018's; **the viewer** is spec
  019's full-screen media viewer.
- **This phone** is the Android phone ZapFast runs on. **The primary phone** is the owner's phone with WhatsApp,
  which this phone is linked to. Data "kept on this phone" never goes to the primary phone.
- **Build-order items** named here are rows of [the build order](../../README.md#build-order): item 11 message
  actions (selection, the quick reaction bar), item 13 media send ([spec 028](../028-media-send/spec.md): the send
  preview, **Gallery** (its in-app photo and video picker), the HD switch, uploads, "Not sent" and Retry), item 14
  voice notes, item 15 share and links (the share sheet entry), item 16 message notifications, item 28 Settings.
  **Step 3a** is [change 020](../020-expressive-overhaul/spec.md)'s step that reworks the conversation and the
  composer. [Spec 015](../015-chat-list/spec.md) is the chat list, with its message previews.
- **Item 13's sender:** item 13's upload queue and its core command. Every send in it has a **send id**, and the core
  answers each with **one outcome event** (sent, or a typed refusal or failure) for that id (spec 028).
- **The panel:** the expression panel that takes the keyboard's place. **A tab:** Emoji, GIFs or Stickers, at the
  panel's foot.
- **Favorites** and **sticker Recent:** the core's two sticker lists, which follow the primary phone: a sticker
  favorited or sent on either shows on both. **Recent emoji** is a different list, kept on this phone only.
- **A pack:** a set of stickers kept on this phone, imported from a signal.art link or from a sticker archive (a
  `.wastickers` or `.zip` file), or added from a pack shared in a chat. **A shared pack:** a sticker pack message
  someone sent in a chat. **The sticker library actions:** adding and removing favorites, removing from sticker
  Recent, importing, adding a shared pack, deleting a pack and making a sticker.
- **The maker:** the screen that makes a sticker from a photo.
- **The key:** the owner's own GIPHY API key (intent question 1). **The proxy:** the proxy the owner may set
  (PRD F-SET-8); when one is set, all the core's traffic, GIPHY's included, goes through it.
- **A round video:** a video message WhatsApp sends as a circle (a "video note"). **A motion photo:** a photo that
  carries a short clip. **A Lottie sticker:** an animated WhatsApp sticker stored as an animation file rather than
  an animated WebP.
- **"You":** the owner's chat with themselves.
- **Reduced motion:** Android's "Remove animations" setting (DESIGN §7). Sizes and radii are in dp.
- **The fork change:** the one change to the core this item needs, listed in full under "The core and the bridge".
- **Intent question N** is a question in [intent.md](intent.md#open-questions); **spec question N** is one at the
  end of this spec.

## What will change

### The emoji button and the panel (F-STK-1, DESIGN EmojiPanel)

- **The emoji button** (`mood`) sits at the start of the composer pill, as the DESIGN conversation mock
  (`screens/Conv-*.png`) draws it. Tapping it hides the keyboard and opens the panel; the button becomes a
  keyboard button (`keyboard`, selected, `secondaryContainer`), which brings the keyboard back and closes the panel.
  Tapping the message field also brings the keyboard back and closes the panel.
- **The panel** sits where the keyboard was, on `surfaceContainerLow` with a top radius of 28, at the keyboard's last
  height, or 360 before the keyboard has been seen on this phone. It is never lower than 280 nor taller than half the
  screen, so a floating, split or hardware keyboard and landscape still give a usable panel. All three tabs keep that
  height, so switching tabs does not move the conversation. The tabs are a connected button group at the panel's
  foot: **Emoji**, **GIFs**, **Stickers**.
- **It opens on the tab used last** (assumption: the mocks do not say), on Emoji the first time.
- **Searching:** tapping a tab's search field brings the keyboard up for it, and the results show in the space above
  the keyboard; with less than 120 left there, the panel shows the search field and a single row of results. The
  first back, or the keyboard's own close, returns the panel to its height with the results kept; the next back
  closes the panel.
- **Back** closes the panel, not the conversation. Rotation and a trip to another app keep the panel, its tab, its
  scroll and its search.
- **While a message is being edited** (spec 018), only the Emoji tab is offered; GIFs and Stickers show disabled, with
  "Finish editing to send a sticker or GIF" when tapped.
- **A reply that is open** (spec 018) is used by the sticker or GIF sent next, and then closes, as sending text does.
  Text already typed stays in the field when a sticker or GIF is sent.
- The panel shows only where the composer does: a chat the owner cannot write in has no composer (spec 018) and so no
  panel.

### The Emoji tab (DESIGN EmojiPanel; owner, intent question 3)

- **ZapFast's own grid**, as the mock draws it, from the core's emoji list, not Android's ready-made picker (the TRD
  line changes, see Concerns). The bridge hands over the whole list, and only emoji this phone can draw are offered.
- **At the top,** a search field, "Search emoji". **Under it,** a row of category icons: Recent, Smileys, People,
  Animals and nature, Food and drink, Activities, Travel and places, Objects, Symbols, Flags, then a backspace button;
  the current icon on `secondaryContainer`, radius 12. Tapping an icon scrolls the grid to it, and scrolling the grid
  moves the selection. At large text the row scrolls sideways, with the backspace button kept in view at its end.
- **The grid:** 8 columns, every category in turn under its heading (`labelMedium`), one heading per icon, in the
  order of the icon row ("SMILEYS", "PEOPLE" and so on, where the mock draws one heading for both).
- **Recent emoji:** the last 32 emoji used, newest first, kept on this phone. An emoji counts as used when it is put
  into a message from the panel or used to react from the "+" sheet. When the list is empty, its heading and icon are
  hidden.
- **A tap** puts the emoji into the message at the cursor, replacing any selected text. At spec 018's length limit
  the tap is ignored and plays the `REJECT` haptic. The send button turns on as it does for typed text.
- **Skin tones:** an emoji that has them shows a small corner mark. A long press opens a row of six (no tone and the
  five tones) above it; picking one puts that emoji in and makes it the tone shown for that emoji from then on, kept
  on this phone. Emoji with two people take one tone for both (assumption, to keep the row to six).
- **Search** uses the core's rule for both this tab and the Stickers tab: an emoji matches when the typed words
  appear anywhere in its English name or shortcode, ignoring case, from two letters. Results show in one grid
  without headings; "No emoji found" when nothing matches. The core's list has names and shortcodes, not keywords.
- **Backspace** deletes the character before the cursor (a whole emoji counts as one); held, it repeats (owner, spec
  question 8).

### The GIFs tab and the key (F-STK-5, DESIGN GifPanel; owner, intent question 1)

- **No key yet:** the tab shows a card instead of results: "GIF search uses GIPHY. Add your own GIPHY API key to
  search GIFs here.", a field "GIPHY API key", **Get a key** (opens GIPHY's developer page in the browser) and
  **Save**. The Emoji and Stickers tabs work without a key.
- **The key** is kept on this phone, encrypted with the Android Keystore through ZapFast's existing secret store, and
  is never logged and never in a screenshot test. Once saved it is shown only as its last four characters
  ("•••• a1b2"). It goes to the core with each search, and the core never stores it.
- **Changing or removing the key:** an overflow menu on the tab has **Change key**, which opens the key card with an
  empty field, and **Remove key**, which asks "Remove your GIPHY key? GIF search stops until you add one." with
  **Remove** and **Cancel**. Item 28's Settings takes these over later (owner, spec question 16).
- **With a key:** a search field, "Search GIPHY", and under it the line **"Powered by GIPHY"** (GIPHY's API terms ask
  for it). Under that, chips with the owner's last eight GIF searches, newest first, kept on this phone; there are
  none until the first search. A tap on a chip searches again (owner, spec question 5).
- **Results:** a two-column masonry of tiles, each at its GIF's shape, radius 14, with a "GIF" badge, as the mock
  draws it. With an empty field the tab shows GIPHY's trending GIFs. Typing searches once the owner pauses, and more
  load when the owner scrolls near the end; the plan sets both values and AC-15 uses them.
- **Results already loaded stay** while the panel is closed and opened again or another tab is used, and are
  fetched again only for a new search, Try again, or a new key, to spend as little of the key's hourly limit as
  possible.
- **Tiles** show their still picture first, then move once their moving preview has downloaded, only while on screen;
  under reduced motion they show their first frame.
- **Failures:** offline, "You're offline. GIFs load when you're back online.", and the tab loads again by itself once
  the connection is back; GIPHY's hourly limit reached, "GIPHY's limit for this key is reached. Try again later."
  with the results already loaded kept; GIPHY refuses the key, "GIPHY didn't accept this key." with **Change key**;
  nothing found, "No GIFs found"; any other failure, "Couldn't load GIFs." with **Try again**. Which of these it is
  comes from the core as a kind, never from reading the core's error text.
- **A tap** sends the GIF (see "Sending a sticker or a GIF").
- What the owner searches goes to GIPHY, through the proxy when one is set, and is never logged.

### The Stickers tab (F-STK-2, DESIGN StickerPanel)

- **The pack strip** at the top, as the mock draws it, with a search icon (`search`) at its start (owner, spec
  question 4): then Recent (`history`, selected when the tab opens), Favorites (`star`), each pack's first sticker in
  the owner's order, then **"+"** (`add`) and **Manage** (`tune`). Tapping an entry scrolls to it; scrolling moves
  the selection.
- **The grid:** 4 columns, one scroll with a heading per section: "RECENT", "FAVORITES", then each pack by its name.
  Recent and Favorites are the core's lists, so they show what was sent or favorited on the primary phone too.
- **Empty sections:** Recent "Stickers you send show here."; Favorites "Tap a sticker in a chat to add it to
  favorites."; with no packs, nothing after Favorites but "+" and Manage.
- **A tap** sends the sticker (see "Sending a sticker or a GIF").
- **A long press** opens a small sheet: **Add to favorites** or **Remove from favorites**, and, in Recent only,
  **Remove from Recent**, which removes it from sticker Recent on the primary phone too.
- **"+"** opens a menu: **Make a sticker** (the maker), **Import from a link** and **Import a file** (see "Packs").
- **Search:** the search icon opens a field, "Search stickers". It uses the core's sticker search: stickers tagged
  with a typed emoji, with an emoji whose name matches the typed words (the Emoji tab's rule), or in a pack whose
  name matches, in one grid; "No stickers found" when nothing matches.
- **Animated stickers** in the grid move while on screen and stop off it; under reduced motion they show their first
  frame. The plan sets how many move at once, by measuring on the OnePlus.

### Sending a sticker or a GIF

- **A tap sends at once,** with no preview, replying to the open reply if there is one. The sticker or GIF shows in
  the conversation at once as sending (the clock), then sent.
- **It goes through item 13's sender** (owner, spec question 10), so it gets item 13's states and words: while not
  connected it reads "Waiting for connection" and goes by itself once connected; when it fails it reads **"Not sent"**
  with **Retry**, and Retry sends it again; a refusal shows item 13's words for its reason.
- **It goes ahead** of photos and videos still waiting to upload, after the one already uploading, which it never
  stops (owner, spec question 11).
- **A GIF from the GIFs tab** keeps its GIPHY record for Retry; the core downloads the GIF's video itself when it
  sends. A sticker keeps its file.
- A sent sticker goes into sticker Recent, here and on the primary phone (the core does this).
- Sending a sticker or GIF plays the `CONFIRM` haptic (DESIGN §7), as sending text does (spec 018). A tap the app
  knows will be refused, such as in a chat the owner can no longer write in, plays `REJECT` and sends nothing.

### Stickers in the conversation (F-STK-2, F-STK-6; owner, intent question 9)

- **A sticker** shows as the sticker itself with no bubble, 160 square as DESIGN StickerPanel's sent sticker is, at
  the side of whoever sent it; the time and ticks sit in a small pill on `surfaceContainer` at its lower end. A quote
  shows above it and reactions under it, as on other messages.
- **Downloading:** a sticker downloads by itself when it scrolls into view, whatever the auto-download settings say
  (owner, spec question 3), and on roaming too; under Android's Data Saver it waits for a tap (owner, spec question
  14). Until it has downloaded, a soft square holds its place; a download that fails shows "Sticker" with a download
  button, as spec 019's media do. Stickers received before this item show the same way once it lands.
- **Animated stickers** move while on screen and stop off it; under reduced motion they show their first frame.
  Stickers in the conversation do not count toward spec 019's limit of two moving GIFs; the plan sets their own
  limit by measuring (owner, spec question 17).
- **A Lottie sticker** plays with the Lottie library (lottie-compose, TRD T-09). One the library cannot read is
  turned by the core into an animated WebP, as TRD §7.6 and TRD TR-7 plan (owner, spec question 13); one the core
  cannot turn either shows the "Sticker" label.
- **A tap** opens a sheet with **Add to favorites** or **Remove from favorites**, and **View pack** when the same
  sticker is in one of the owner's packs. "The same sticker" means the same file content: the core names each sticker
  by its content's SHA-256, and the bridge compares by that, so the sheet's row and "View pack" are always right.
  A sticker carries its pack's name inside it, but that cannot open a pack the owner does not have, so such a sticker
  offers no "View pack". A Lottie sticker offers no "Add to favorites", because the core cannot send one back.
- **A long press** is item 11's selection; a sticker can be replied to, reacted to, forwarded, starred and deleted
  there like any message.
- **A shared pack** shows as a card: the pack's name, its publisher, "{count} stickers", any caption, and a **View**
  button. **View** downloads the pack (a ring while it does) and opens the pack's screen with **Add to my stickers**.
  If the pack cannot be downloaded, the card shows "Couldn't open this sticker pack." with **Try again**.

### Packs (F-STK-3; owner, intent questions 4 and 5)

- **A pack's screen:** the pack's name, its publisher when it has one (shared packs do; revision 1),
  "{count} stickers", and a 4-column grid; a tap on a sticker opens the same sheet as in the panel. For a shared pack,
  **Add to my stickers**, which reads **Added** once added or when a pack of the same name is already the owner's;
  for the owner's own pack, **Delete pack**.
- **Manage** opens **Sticker packs**: the owner's packs in their order, each with its first sticker, name and count,
  and a drag handle (`drag_indicator`); dragging sets the order, kept on this phone (owner, intent question 4); new
  packs go to the end. A tap opens the pack's screen. An **Import** button opens the same menu as "+", without
  "Make a sticker".
- **Import from a link:** a dialog with a field for a signal.art sticker link and **Import**. A link that is not a
  signal.art sticker link is refused before anything is fetched: "This isn't a signal.art sticker link." The import
  contacts Signal's servers, through the proxy when one is set.
- **Import a file:** Android's file picker for a sticker archive (no storage permission). The core checks the file
  within its own size limits; one it cannot read is refused: "Couldn't import this file."
- **One import at a time:** while one runs, a progress row shows in Sticker packs and the import buttons are
  disabled. It ends with `Added sticker pack '{name}'`, `Couldn't add this sticker pack.`, or, for a pack whose name
  the owner already has, `You already have '{name}'.`; the panel shows a new pack without a refresh. Offline, the link
  import and View read "You're offline. Try again when you're back online."
- **Delete pack:** a dialog `Delete '{name}'? Its stickers leave your sticker panel. Stickers you already sent stay
  in your chats.` with **Delete** and **Cancel**. Favorites that came from it stay favorites.

### The maker (F-STK-4; owner, intent question 6)

- **Make a sticker** opens Android's photo picker for one photo (no storage permission). The app prepares the photo
  as item 13 does: HEIC and AVIF become JPEG and the photo is turned upright. The maker shows it with a square crop
  the owner moves and sizes (the largest centred square to start), a switch **Keep see-through parts** when the photo
  has any (the app checks), on by default, and an optional emoji field for up to three emoji the sticker is tagged
  with. With no emoji, the sticker is found by search only through its pack.
- **Buttons:** **Add to favorites**, and, when the maker was opened from a chat's panel, **Send**, which sends it in
  that chat (with the open reply) through item 13's sender and adds it to favorites. "Add to favorites" ends with
  "Added to favorites". A sticker that cannot be made ends with "Couldn't make this sticker." and the maker stays
  open. A made sticker lives in Favorites; removing it from Favorites, here or on the primary phone, removes it from
  the panel except for sticker Recent.
- **From the share sheet:** a second share entry, **Make sticker**, for a single picture shared from another app,
  opens the maker on it. It has no chat, so it ends with "Add to favorites" only, and the owner sends the sticker
  later from the panel (owner, spec question 6).

### Keyboard GIFs and stickers (F-CMP-12; owner, intent question 10)

- ZapFast tells the keyboard it also takes GIFs, short MP4s and WhatsApp stickers, on top of item 13's JPEG, PNG and
  WebP pictures. A keyboard marks a WebP as a sticker through the content type it sends (`image/webp.wasticker`).
- **A GIF** from the keyboard is sent at once as a GIF: the app turns it into the short looping video WhatsApp uses,
  with item 13's video tools, and it goes through item 13's sender. **A short MP4** from the keyboard (no sound track,
  at most 15 seconds) goes the same way without turning. A GIF the app cannot turn shows a snackbar "Couldn't send
  this GIF." with **Send as file**, which sends it as a document as item 13 does.
- **A sticker** from the keyboard is sent at once as a sticker, as the keyboard gave it.
- Any other picture still opens item 13's send preview.
- **A GIF picked in Gallery** goes as a GIF too, through item 13's send preview, where the HD switch does not apply
  (owner, spec question 1). If the app cannot turn it, the preview says "This GIF will go as a file." and it goes as a
  document, as item 13 sends it today.

### The quick bar's "+" (F-ACT-1; item 11's intent question 3)

- Item 11's quick reaction bar gets **"+"** after its six emoji, as DESIGN §8 draws it. It opens the Emoji tab alone
  as a sheet over the conversation, with search, Recent emoji and skin tones; a tap reacts with that emoji and closes
  the sheet and the selection.
- **Assumption until item 11's spec merges (PR 74):** the bar shows the current reaction highlighted, choosing it
  again removes it, and choosing another replaces it; the "+" sheet follows the same rules for any emoji.

### Round videos (F-MED-8; owner, intent question 8)

- **A round video** shows as a circle with its first frame, the length, and a play icon, and downloads as spec 019's
  videos do. A tap plays it inside the circle with sound, with a progress ring round its edge; a second tap pauses;
  at the end it goes back to its first frame. A button at the circle's corner (`open_in_new`) opens it in the viewer.
- Only one thing plays at a time: starting a round video stops a voice note or another inline player, as spec 019's
  inline players do. Leaving the conversation pauses it.
- Under reduced motion nothing changes: it plays only when tapped.

### Motion photos (F-MED-10; owner, intent question 7)

- **In the conversation,** a motion photo shows a small "Motion" label at its top start; a tap opens the viewer as for
  any photo. A long press is item 11's selection.
- **In the viewer,** on a motion photo only, the hint under the photo reads "Hold to play". Pressing and holding the
  photo plays its clip without sound (owner, spec question 7), downloading it first with a small ring, for as long as
  the press lasts; letting go returns to the photo. A press that turns into a pinch, a pan or a swipe does not play
  the clip and zooms or moves as the viewer does. A clip that cannot be downloaded shows "Couldn't load the motion."

### The core and the bridge

The fork change, in full, made in one fork pull request on top of item 13's fork change:

1. **Import a sticker archive from a file the app hands over,** not only from the desktop app's own file dialog.
2. **Typed results** for the three sticker library actions that today end only in an English notice: importing a
   pack (link or file), adding a shared pack, and making a sticker. Each gives success (with the pack's name, or the
   made sticker's file) or a kind of failure. The other library actions already end by sending the sticker lists
   again, and the panel watches for that.
3. **Stickers and GIFs in item 13's sender** (owner, spec question 10): item 13's file send gains a kind, media,
   sticker or GIF, so a sticker and a GIF from the keyboard, Gallery, the panel or the maker go through it. Sending a
   GIF from the GIFs tab, which the core downloads itself, takes item 13's send id and ends with its one outcome
   event too.
4. **GIPHY failures by kind** (owner, spec question 12): a GIF search or trending failure carries a kind (bad key,
   limit reached, offline, other) in place of English text with the key's address in it.
5. **A Lottie sticker turned into an animated WebP** (owner, spec question 13), for the app to ask for one the
   Lottie library cannot read, using the core's existing Lottie reader and its limits.
6. **The emoji name matcher made public,** so the Emoji tab and the sticker search use one rule.

Nothing beyond these six changes in the core. These already exist and cross the bridge with this item: the sticker
lists and their emoji tags, the sticker search, adding and removing favorites, removing from sticker Recent,
importing a signal.art link, viewing and adding a shared pack, deleting a pack, making a sticker, GIF search and
trending with the key, a GIF tile's still picture and moving preview, sending a GIF, a motion photo's clip, the emoji
list, and the messages' sticker, shared pack, round video and motion photo details (today the bridge shows them as
labels). The bridge finds a sticker's favorite by its content's SHA-256 (lowercase hex), the core's own name for it.

### What differs from the design

- The emoji category row has ten category icons, with Symbols, and a backspace button at its end, where the mock has
  nine icons (owner, spec question 8).
- The sticker pack strip starts with a search icon; the mock has none (owner, spec question 4).
- The GIF chips are the owner's last eight searches, not the mock's suggestions (owner, spec question 5); "Powered by
  GIPHY" sits under the GIF search field; an overflow menu holds Change key and Remove key.
- Every tab is the keyboard's height (360 at first), where the GifPanel mock is 420, so switching tabs does not move
  the conversation.
- The emoji grid has one heading per category, where the mock has "SMILEYS & PEOPLE".
- The GIFs and Stickers tabs show disabled while a message is being edited.
- The pack's screen, Sticker packs, the maker, the key card, the sticker sheet, the shared pack card, a round video
  and a motion photo have no mock: their screenshots need the owner's approval (DESIGN §13).
- DESIGN AttachSheet's Sticker button stays out (owner, item 13).

## What will not change

- **The composer** (spec 018): typing, sending text, replies, edits and drafts; the mic and attach buttons (items 13
  and 14). The attach sheet keeps item 13's three buttons.
- **Spec 019's media bubbles and viewer**, apart from the round video and motion photo additions.
- **The chat list's and notifications' words for a sticker:** spec 015's previews have them, and item 16's spec gives
  them for notifications; this item does not change them.
- **Not in this item:** making local packs and filing stickers into them, sending a whole pack, the core's list of
  stickers others sent, recording round videos, and sending motion photos. The PRD does not ask for them.
- **No new permission.** The photo and file pickers need none.

## Rules and edge cases

- **The real account.** Every sticker and GIF sent is real, and favorites and sticker Recent change on the primary
  phone too. Hands-on runs send only in "You" and the contact chat the owner names for the run; one test sticker is
  favorited and removed afterwards; one test pack is imported and deleted at the end (owner, intent question 11).
- **A tap sends:** with no preview, a mis-tap sends to the chat open on screen. Like a text sent by mistake, it can be
  deleted for everyone with item 11's actions.
- **Test data:** made-up stickers, packs and GIFs (DESIGN §12), and the fake core. No real sticker, GIF, search, key
  or pack in fixtures, screenshots or logs.
- **Logs** never hold message text, searches, the key, GIF addresses, sticker file names or pack names (F-SEC-8).
  The bridge passes on a GIPHY failure's kind only, never its text.
- **Limits:** the core's own limits on archives and Lottie stickers apply (archive and file sizes, frame count,
  picture size); a file over them is refused as unreadable. A pack has at most what the core imports.
- **A favorite changed on the primary phone** shows in the panel when the core reports it, without a refresh.
- **Unlink and relink** (owner, spec question 15): Recent emoji, the GIF searches and the pack order are cleared, as
  the packs go with the account's data; the skin tones and the key stay. If the Keystore can no longer read the key,
  the GIFs tab shows the key card again with "Add your GIPHY key again."
- **The panel and accessibility:** emoji cells read their names ("grinning face"); sticker tiles read "Sticker" and
  their first emoji's name; GIF tiles read "GIF"; tabs and strip buttons read their names; backspace reads "Delete";
  a sticker message reads "Sticker" and its emoji, a round video "Video message, {length}", a motion photo "Photo with
  motion". At 200 % text nothing is clipped; the grids keep their columns, the labels wrap, and the category row
  scrolls.
- **Large lists:** moving tiles and stickers decode only while on screen, and the plan sets how many move at once.

## Alternatives considered

- **Android's ready-made emoji picker** (TRD §7.6): no search field and not DESIGN EmojiPanel's look. Rejected by the
  owner ([intent question 3](intent.md#open-questions)).
- **A GIPHY key built into the app:** anyone could take it from the public APK. Rejected by the owner (intent
  question 1).
- **The app downloading GIF previews itself** (TRD §7.6): the core already downloads them through the proxy, so a
  second downloader would only repeat it. Rejected by the owner (spec question 2).
- **A preview before a keyboard GIF or a panel sticker goes:** safer against a mis-tap, but an extra step WhatsApp's
  own panel does not have. Rejected by the owner (intent question 10).
- **Playing a motion photo's clip on a long press in the conversation** (F-MED-10's words): it clashes with item 11's
  selection. Rejected by the owner (intent question 7).
- **Separate send ids for stickers and GIFs** beside item 13's sender: three more paths to the same states. Rejected
  by the owner (spec question 10).
- **Recent emoji following the primary phone:** WhatsApp does not share it with linked devices, so it is kept on this
  phone.

## Risks and limits

- **Turning a GIF into a video on the phone** is new work on top of item 13's video tools; some GIFs may fail, and
  "Send as file" or the document fallback is the way out. The plan proves it on made-up GIFs before anything else.
- **Lottie stickers** may not all play in the Lottie library (TRD TR-7); the core's fallback covers most of the rest.
  The plan checks made-up samples, and the hands-on run checks real ones received in the named chats.
- **APK size:** the APK is already 0.2 MB over the 45 MB target (NFR-8, item 13's plan), and the Lottie library adds
  to it. The plan measures it and reports the size to the owner before the build is accepted.
- **Keyboard stickers:** a keyboard that offers its stickers as plain PNGs (not marked as stickers) sends them through
  item 13's preview as photos.
- **Third parties:** GIPHY gets the owner's searches and the key; Signal's servers get the signal.art link. Both go
  through the proxy when one is set.
- **GIPHY's hourly limit:** a new key's limit is low (GIPHY's beta keys); the tab keeps what it loaded and says when
  the limit is reached.

## Acceptance criteria

| ID | When | Then | Checked by |
|---|---|---|---|
| AC-1 | The emoji button, then the keyboard button, then the message field | The panel opens at the keyboard's height (360 the first time, within 280 and half the screen) on the last tab, the button turns to the keyboard; the keyboard comes back and the panel closes | UI test on the fake core |
| AC-2 | Each tab, in light and dark | Emoji, Stickers and GIFs match DESIGN EmojiPanel, StickerPanel and GifPanel, apart from "What differs from the design" | Screenshot tests |
| AC-3 | Back with the panel open; search with the keyboard up, back, back; rotation with a search typed | Back closes the panel only; with search, the first back lowers the keyboard and the second closes the panel; the tab, scroll and search are kept | UI test |
| AC-4 | Editing a message, then the GIFs tab | GIFs and Stickers are disabled with the words given | UI test |
| AC-5 | Tap an emoji with text selected; at the length limit; long press one with tones and pick a tone | The emoji replaces the selection; at the limit nothing is added and `REJECT` plays; the tone is put in and shown for that emoji from then on | UI test; unit test |
| AC-6 | Search "heart", "HEART", "art", "h", "zzzz" | Matching emoji anywhere in the name or shortcode in one grid; the same for any case; "h" alone searches nothing; "No emoji found" | Unit test |
| AC-7 | Use 40 emoji; the backspace, tapped and held | Recent holds the last 32, newest first, kept after a restart; one emoji deleted per tap, repeating while held | Unit test; UI test |
| AC-8 | The Stickers tab with recent, favorites and two packs, and empty | Strip with the search icon, sections as described; the empty words | Screenshot tests; view model test |
| AC-9 | Tap a sticker, and a GIF, with a reply open and text typed | Each is sent as a reply, shows sending then sent, the reply closes, the text stays, `CONFIRM` plays | View model test on the fake core |
| AC-10 | A sticker or GIF sent while not connected; one that fails; Retry; a sticker while a video uploads and two photos wait | "Waiting for connection", then sent once connected; "Not sent" with Retry, and Retry sends it; the sticker goes after the video and before the photos | Repository test on the fake core |
| AC-11 | Long press a sticker in Recent; "Remove from Recent"; "Add to favorites" | The sheet's rows as described; the core is asked to remove or add | View model test on the fake core; hands-on |
| AC-12 | A favorite added on the primary phone | It shows in Favorites without a refresh | View model test on the fake core; hands-on |
| AC-13 | The GIFs tab with no key; a key saved; Change key; Remove key; GIPHY refuses it; the key unreadable after relink | The key card; trending GIFs and "Powered by GIPHY"; the empty card; the dialog and the key card; "GIPHY didn't accept this key." with "Change key"; "Add your GIPHY key again." | View model test on the fake core; hands-on |
| AC-14 | The key, wherever it goes | Encrypted on the phone; never in logcat, screenshots or the repository; shown only as its last four | Unit test; hands-on log check |
| AC-15 | Type a GIF search, pause, scroll to the end; offline then online; the hourly limit; an error; nothing found; close and open the panel | Results after the plan's pause, more near the end; each failure's exact words; reloaded once online; loaded results kept at the limit and on reopening, with no new request | View model test on the fake core |
| AC-16 | Search GIFs three times; a chip; unlink | The last searches as chips, newest first, at most eight; a chip searches again; no chips after unlink | View model test; unit test |
| AC-17 | GIF tiles and animated stickers on and off screen, and under reduced motion | They move only on screen; their first frame under reduced motion | UI test |
| AC-18 | Tap a GIF | It is sent as a GIF and shows sending then sent | View model test on the fake core; hands-on |
| AC-19 | A received still sticker, an animated one, a Lottie one, one the library cannot read, one the core cannot turn, one still downloading, one under Data Saver | Bare 160 stickers with the time pill; animated ones move; the core's WebP plays; the "Sticker" label; the soft square; waits for a tap under Data Saver | Screenshot tests; UI test; unit test |
| AC-20 | Tap a received sticker that is in a pack, one that is a favorite, one in no pack, a Lottie one | "View pack" and "Add to favorites"; "Remove from favorites"; no "View pack"; no "Add to favorites" | View model test on the fake core |
| AC-21 | A shared pack card, "View", "Add to my stickers", the same pack again; a pack that fails; offline | The pack's screen; "Added"; the new pack in the panel; "Added" on the second open; "Couldn't open this sticker pack."; the offline words | View model test on the fake core; hands-on with the owner's test pack |
| AC-22 | Import a signal.art link, a wrong link, a good file, a broken file, a pack already present, a second import while one runs | The progress row and the pack with its words; the refusal before any fetch; "Couldn't import this file."; "You already have"; the import buttons disabled | View model test on the fake core; fork tests; hands-on |
| AC-23 | Drag a pack; restart; delete a pack and confirm | The new order in the panel and kept; the dialog's words; the pack gone, favorites from it kept | View model test; unit test; hands-on |
| AC-24 | Search stickers by an emoji, a word and a pack name, and nothing | Matching stickers in one grid; "No stickers found" | Unit test; view model test on the fake core |
| AC-25 | Make a sticker from a HEIC portrait photo with a crop, see-through parts and two emoji; Send; Add to favorites; a photo that fails | The photo upright; sent in the chat and in favorites; "Added to favorites"; "Couldn't make this sticker." with the maker open | View model test on the fake core; hands-on in "You" |
| AC-26 | Share one picture from another app to "Make sticker" | The maker opens on it and ends with "Add to favorites" only | Hands-on |
| AC-27 | Insert a GIF, a short MP4, a sticker and a PNG from the keyboard; a GIF that cannot be turned | GIF and MP4 sent as GIFs, the sticker sent as given; the PNG opens item 13's preview; "Couldn't send this GIF." with "Send as file" | UI test; instrumented test of the turning (`phone-tests.ps1`); hands-on with the phone's keyboard |
| AC-28 | Pick a GIF in Gallery; one that cannot be turned | It goes as a GIF with no HD switch; "This GIF will go as a file." and it goes as a document | View model test on the fake core; hands-on |
| AC-29 | The quick bar's "+", search, pick a tone | The emoji sheet; the reaction is sent and the selection ends | UI test on the fake core |
| AC-30 | A round video: tap, tap, play to the end, the corner button, start a voice note, leave the chat | Plays in the circle with sound and a ring; pauses; back to its first frame; the viewer; the round video stops; paused on leaving | UI test; hands-on |
| AC-31 | A motion photo in the chat and in the viewer: hold, let go, pinch; a clip that fails | The "Motion" label and "Hold to play"; the clip plays silently while held and stops on release; a pinch zooms; "Couldn't load the motion." | UI test on the fake core; hands-on |
| AC-32 | The screens with no mock, in light and dark | The owner has approved their screenshots | Screenshot tests; the owner's approval |
| AC-33 | TalkBack and 200 % text on the panel, the pack screens and the maker | Every control labelled as listed; nothing clipped; the category row scrolls | Hands-on checklist row (the plan names it) |
| AC-34 | Any of the above in use | No search, key, GIF address, sticker or pack name in logcat | Hands-on checklist row (log check) |

## Concerns

- **The TRD differs here** (the owner makes TRD edits): §7.6 and the library line name Android's ready-made emoji
  picker (owner, intent question 3, replaces it); §7.6 has the app stream GIF previews itself (owner, spec question
  2, uses the core's); §7.6's pooled player for GIF tiles goes with it. TRD T-09's Lottie library and §7.6's core
  fallback stay as the TRD has them (owner, spec question 13).
- **The PRD and DESIGN differ here:** F-MED-10's long press in the conversation moves to the viewer (owner, intent
  question 7); the design differences are listed under "What differs from the design".
- **DESIGN's icon list** gains `backspace` for the Emoji tab's delete button (owner, spec question 8).
- **Spec 028 changes** (owner, spec questions 1 and 10): its line "A GIF picked in Gallery goes as a document until
  item 19" gets a revision line pointing here, and its sender gains the sticker and GIF kinds and the order rule.
- **The fork change** sits on top of item 13's fork change, so item 13's must be merged first; it rebuilds the core
  in CI once.
- **Item 11's spec** is not merged yet (PR 74); the quick bar's "+" follows the assumption written above until it is.
- **The build waits** for step 3a, which reworks the screens this item draws on, and for items 11, 13 and 15 (the
  quick bar, item 13's sender, the share entry). Plan part 2, the screens, is written once step 3a merges; part 1
  (the fork change, the bridge, the data and the rules) can be written now. Round videos and motion photos need only
  spec 019 and step 3a, so plan part 2 may build them first.

## Questions for the owner

1. **GIFs picked in Gallery.** Item 13 sends a GIF picked in Gallery as a document "until item 19". With the fork
   change able to send a GIF as a GIF, should a Gallery GIF go as a GIF from then on, through item 13's preview?
   Recommendation: yes; spec 028 gets a revision line.
   **Answer (owner, 2026-12-22):** yes.
2. **GIF previews.** The TRD has the app download each GIF tile's moving preview itself. The core already does it,
   through the proxy. Use the core's, and change the TRD line? Recommendation: yes.
   **Answer (owner, 2026-12-22):** yes.
3. **Downloading stickers.** Stickers are small. Download every sticker by itself when it scrolls into view, whatever
   the auto-download settings say? Recommendation: yes.
   **Answer (owner, 2026-12-22):** yes.
4. **Sticker search.** F-STK-1 asks for search on every tab, but the Stickers mock has no search field. Add a search
   icon at the start of the pack strip that opens a field? Recommendation: yes.
   **Answer (owner, 2026-12-22):** yes.
5. **The chips under GIF search.** The mock shows suggestion chips. GIPHY's suggestions would need another fork
   change. Show the owner's last eight GIF searches instead, kept on this phone, with none until the first search?
   Recommendation: yes.
   **Answer (owner, 2026-12-22):** yes.
6. **Where the share sheet's maker ends.** Opened from another app, the maker has no chat. End it with "Add to
   favorites" only, so the owner sends it later from the panel? Recommendation: yes.
   **Answer (owner, 2026-12-22):** yes.
7. **Motion photo sound.** Play the clip with its sound while held? Recommendation: no sound, so holding a photo never
   makes a noise in a quiet room.
   **Answer (owner, 2026-12-22):** yes to the recommendation: no sound.
8. **A backspace in the Emoji tab.** The mock has none, so deleting means switching back to the keyboard. Add a
   backspace button at the end of the category row? Recommendation: yes.
   **Answer (owner, 2026-12-22):** yes.
9. **EGM review of this spec** (CLAUDE.md, the cycle, step 4): install the EGM add-on for this thread session and run
   it here, run it in your own session, or skip it? Recommendation: install it here; it needs your yes to install.
   **Answer (owner, 2026-12-22):** yes, install it for this thread session and run it here.

The EGM review raised eight more:

10. **How stickers and GIFs are sent.** Through item 13's sender, with a sticker or GIF kind, so they get its
    "Waiting for connection", "Not sent" and Retry? Or three separate send paths? Recommendation: item 13's sender.
    **Answer (owner, 2026-12-22):** yes.
11. **Their place in the queue.** A sticker or GIF goes ahead of photos and videos still waiting, never stopping the
    one uploading? Recommendation: yes.
    **Answer (owner, 2026-12-22):** yes.
12. **GIPHY's limit.** The core reports it as its own kind (one fork line), so the tab can say so? Recommendation:
    yes.
    **Answer (owner, 2026-12-22):** yes.
13. **Lottie stickers the library cannot read.** The core turns them into an animated WebP (one fork line, TRD §7.6's
    fallback), or show the "Sticker" label? Recommendation: the core turns them.
    **Answer (owner, 2026-12-22):** yes.
14. **Roaming and Data Saver.** Stickers still download on roaming, and under Data Saver wait for a tap?
    Recommendation: yes.
    **Answer (owner, 2026-12-22):** yes.
15. **Unlink.** Clear Recent emoji, the GIF searches and the pack order; keep the skin tones and the key?
    Recommendation: yes.
    **Answer (owner, 2026-12-22):** yes.
16. **Changing the key.** Change key and Remove key on the GIFs tab now, moved to Settings by item 28?
    Recommendation: yes.
    **Answer (owner, 2026-12-22):** yes.
17. **Moving stickers in a chat.** They do not count toward spec 019's two moving GIFs; the plan sets their own limit
    by measuring? Recommendation: yes.
    **Answer (owner, 2026-12-22):** yes.

## Revisions

1. 2026-12-22 (owner, plan question 1): a pack's screen shows the publisher on shared packs only. The core does
   not keep an imported pack's publisher, and keeping it would be a seventh fork part.
