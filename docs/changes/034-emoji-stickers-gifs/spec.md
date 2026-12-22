# Spec: emoji, stickers and GIFs

**Status:** Draft
**Triage:** [TR-061](../../triage.md) · **Intent:** [intent.md](intent.md) · **Written:** 2026-12-22
**From:** [build order](../../README.md#build-order) item 19; [PRD §9.8](../../../PRD.md#98-emoji-stickers-and-gifs-stk) F-STK-1 to F-STK-6; [PRD §9.6](../../../PRD.md#96-media-photos-videos-documents-med) F-MED-8, F-MED-10; the parts of F-CMP-12 and F-ACT-1 left to this item; F-SEC-8; [TRD §7.6](../../../TRD.md), T-09, TR-7; [DESIGN.md](../../design/DESIGN.md) §8 (quick reaction bar, expression panel), §11 "EmojiPanel", "StickerPanel", "GifPanel", §12, §13, `screens/EmojiPanel-*.png`, `screens/StickerPanel-*.png`, `screens/GifPanel-*.png`
**Modules:** [04 Media, voice and expressions](../../system-review/04-media-voice-and-expressions.md), [03 Conversation and messaging](../../system-review/03-conversation-and-messaging.md), [08 Notifications and system](../../system-review/08-notifications-and-system.md), [09 Settings, privacy and security](../../system-review/09-settings-privacy-and-security.md), [10 Platform](../../system-review/10-platform.md)
**EGM review:** not run

<!-- Status becomes: Accepted (owner, YYYY-MM-DD) | Superseded by change NNN.
     EGM review becomes the result line written by the egm-gate skill, or: skipped (role, YYYY-MM-DD): reason.
     It must be one of those two before the status is Accepted.
     Behaviour as a user or caller sees it. How to build it belongs in plan.md. -->

## Summary

An emoji button in the composer opens a panel in place of the keyboard, with Emoji, GIFs and Stickers tabs. Emoji go
into the message; a sticker or a GIF is sent at the tap. Stickers show in the conversation as stickers, can be kept
in favorites, and come in packs that can be imported, viewed, deleted and put in order; a sticker can be made from a
photo. Keyboard GIFs and stickers send as GIFs and stickers, the quick reaction bar gets its "+", round videos play
in their circle, and motion photos play their clip in the viewer.

## Words used here

- **From [spec 016](../016-conversation/spec.md#words-used-here) and [spec 019](../019-media-receive/spec.md#words-used-here),
  in short:** **the owner** is the one person who uses ZapFast; **the core** is the Rust WhatsApp engine ZapFast runs
  on, and **the fork** is the owner's copy of it; **the bridge** is the layer the app talks to the core through;
  **the fake core** stands in for the core in tests; **the primary phone** is the owner's phone with WhatsApp, which
  this device is linked to. **The composer** and its pill are spec 018's; **the viewer** is spec 019's full-screen
  media viewer.
- **Build-order items** named here are rows of [the build order](../../README.md#build-order): item 11 message
  actions (selection, the quick reaction bar), item 13 media send (the send preview, uploads, "Not sent" and Retry),
  item 14 voice notes, item 15 share and links (the share sheet entry), item 28 Settings. **Step 3a** is
  [change 020](../020-expressive-overhaul/spec.md)'s step that reworks the conversation and the composer.
- **The panel:** the expression panel that takes the keyboard's place. **A tab:** Emoji, GIFs or Stickers, at the
  panel's foot.
- **Favorites** and **Recent:** the core's two sticker lists, which follow the primary phone: a sticker favorited or
  sent on either shows on both.
- **A pack:** a set of stickers kept on this device, imported from a signal.art link or a `.wastickers` or zip file,
  or added from a pack shared in a chat. **A shared pack:** a sticker pack message someone sent in a chat.
- **The maker:** the screen that makes a sticker from a photo.
- **The key:** the owner's own GIPHY API key (intent question 1).
- **A round video:** a video message WhatsApp sends as a circle (a "video note"). **A motion photo:** a photo that
  carries a short clip.
- **Reduced motion:** Android's "Remove animations" setting (DESIGN §7).
- **The fork change:** the one change to the core this item needs, listed under "The core and the bridge".
  CLAUDE.md's "Bundle core changes" asks for every core change to be decided up front and made in one fork pull
  request.
- **Intent question N** is a question in [intent.md](intent.md#open-questions); **spec question N** is one at the
  end of this spec.

## What will change

### The emoji button and the panel (F-STK-1, DESIGN EmojiPanel)

- **The emoji button** (`mood`) sits at the start of the composer pill, as DESIGN Conv draws it. Tapping it hides the
  keyboard and opens the panel; the button becomes a keyboard button (`keyboard`, selected, `secondaryContainer`),
  which brings the keyboard back and closes the panel. Tapping the message field does the same.
- **The panel** sits where the keyboard was, on `surfaceContainerLow` with a top radius of 28, at the keyboard's last
  height, or 360 dp before the keyboard has been seen on this device. All three tabs keep that height, so switching
  tabs does not move the conversation. The tabs are a connected button group at the panel's foot: **Emoji**,
  **GIFs**, **Stickers**.
- **It opens on the tab used last** (assumption: the mocks do not say; WhatsApp does the same), on Emoji the first
  time.
- **Searching:** tapping a tab's search field brings the keyboard up for it; the panel's results show in the space
  above the keyboard; back, or the keyboard's own close, returns the panel to its height with the results kept.
- **Back** closes the panel, not the conversation. Rotation and a trip to another app keep the panel, its tab, its
  scroll and its search.
- **While a message is being edited** (spec 018), only the Emoji tab is offered; GIFs and Stickers show disabled, with
  "Finish editing to send a sticker or GIF" when tapped.
- **A reply that is open** (spec 018) is used by the sticker or GIF sent next, and then closes, as sending text does.
  Text already typed stays in the field when a sticker or GIF is sent.
- The panel shows only where the composer does: a chat the owner cannot write in has no composer (spec 018) and so no
  panel.

### The Emoji tab (DESIGN EmojiPanel; owner, intent question 3)

- **ZapFast's own grid**, as the mock draws it, from the core's emoji list, not Android's ready-made picker (owner,
  intent question 3; the TRD line changes, see Concerns). Only emoji this phone can draw are offered.
- **At the top,** a search field, "Search emoji". **Under it,** a row of category icons: Recent, Smileys, People,
  Animals and nature, Food and drink, Activities, Travel and places, Objects, Symbols, Flags; the current one on
  `secondaryContainer`, radius 12. Tapping one scrolls the grid to it, and scrolling the grid moves the selection.
  The mock has nine icons and no Symbols; this item adds the tenth (see "What differs from the design").
- **The grid:** 8 columns, every category in turn under its heading (`labelMedium`, as the mock's "SMILEYS &
  PEOPLE"), in the order of the icon row.
- **Recent:** the last 32 emoji used, newest first, kept on this phone. An emoji counts as used when it is put into a
  message from the panel or used to react from the "+" picker. Empty, the Recent heading and icon are not shown.
- **A tap** puts the emoji into the message at the cursor, replacing any selected text, with spec 018's length limit.
  The send button turns on as it does for typed text.
- **Skin tones:** an emoji that has them shows a small corner mark. A long press opens a row of six (no tone and the
  five tones) above it; picking one puts that emoji in and makes it the tone shown for that emoji from then on, kept
  on this phone. Emoji with two people take one tone for both.
- **Search** matches emoji names and keywords from the core's emoji list (English), from the first letter, case-blind,
  in one grid without headings; "No emoji found" when nothing matches.
- **Deleting:** a backspace button at the end of the category row deletes the character before the cursor; held, it
  repeats (owner, spec question 8).

### The Stickers tab (F-STK-2, DESIGN StickerPanel)

- **The pack strip** at the top, as the mock draws it: Recent (`history`, selected first), Favorites (`star`), each
  pack's first sticker in the owner's order, then **"+"** (`add`) and **Manage** (`tune`). Tapping one scrolls to it;
  scrolling moves the selection.
- **The grid:** 4 columns, one scroll with a heading per part: "RECENT", "FAVORITES", then each pack by its name.
  Recent and Favorites are the core's lists, so they show what was sent or favorited on the primary phone too.
- **Empty parts:** Recent "Stickers you send show here."; Favorites "Tap a sticker in a chat to add it to favorites.";
  no packs, nothing after Favorites but "+" and Manage.
- **A tap** sends the sticker (see "Sending a sticker or a GIF").
- **A long press** opens a small sheet: "Add to favorites" or "Remove from favorites", and, in Recent only,
  "Remove from Recent" (it leaves Recent on the primary phone too).
- **"+"** opens a menu: "Make a sticker" (the maker), "Import from a link" and "Import a file" (Packs).
- **Search:** a search icon (`search`) at the start of the pack strip opens a field, "Search stickers" (owner, spec
  question 4). It finds stickers tagged with a typed emoji, or with an emoji whose name matches the typed words, in one
  grid; "No stickers found" when nothing matches.
- **Animated stickers** in the grid move while on screen and stop off it; under reduced motion they stay still.

### The GIFs tab and the key (F-STK-5, DESIGN GifPanel; owner, intent question 1)

- **No key yet:** the tab shows a card instead of results: "GIF search uses GIPHY. Add your own GIPHY API key to
  search GIFs here.", a field "GIPHY API key", **"Get a key"** (opens GIPHY's developer page in the browser) and
  **"Save"**. The Emoji and Stickers tabs work without a key.
- **The key** is kept on this phone, encrypted with the Android Keystore, and is never shown again in full (the
  field shows its last four characters when changed), never logged, and never in a screenshot test. Item 28's
  Settings gets a row to change or remove it; until then it is changed when GIPHY refuses it.
- **With a key:** a search field, "Search GIPHY"; under it, chips with the owner's last eight GIF searches, newest first, kept on this phone, none until the first
  search, a tap searching again (owner, spec question 5); then a two-column masonry of
  tiles, each at its GIF's shape, radius 14, with a "GIF" badge, as the mock draws it. With an empty field the tab
  shows GIPHY's trending GIFs; typing searches after a short pause; more load as the owner scrolls near the end.
  A line **"Powered by GIPHY"** sits under the search field (GIPHY's terms ask for it; the mock has none).
- **Tiles** show their still picture first, then move once their moving preview has downloaded, only while on screen;
  under reduced motion they stay still.
- **Failures:** offline, "You're offline. GIFs load when you're back online."; any other failure, "Couldn't load
  GIFs." with "Try again"; nothing found, "No GIFs found"; GIPHY refuses the key, "GIPHY didn't accept this key."
  with "Change key", which opens the key card with the field empty.
- **A tap** sends the GIF (see "Sending a sticker or a GIF").
- What the owner searches goes to GIPHY (through the proxy set in F-SET-8) and nowhere else, and is never logged.

### Sending a sticker or a GIF

- A tap sends at once, with no preview, replying to the open reply if there is one. The sticker or GIF shows in the
  conversation at once as sending (the clock), then sent; when it fails it shows **"Not sent"** with **Retry**,
  as item 13's uploads do, and Retry sends it again. A send refused because the owner is offline or the chat cannot
  take it shows the same, with item 13's words for the reason.
- A sent sticker goes into Recent, here and on the primary phone (the core does this).
- Sending a sticker or GIF plays the `CONFIRM` haptic, as sending text does (spec 018).

### Stickers in the conversation (F-STK-2, F-STK-6; owner, intent question 9)

- **A sticker** shows as the sticker itself with no bubble, at the size DESIGN StickerPanel's sent sticker has, at
  the side of whoever sent it; the time and ticks sit in a small pill on `surfaceContainer` at its lower end. A quote
  shows above it and reactions under it, as on other messages.
- **Downloading:** a sticker downloads by itself when it scrolls into view, whatever the auto-download settings say
  (owner, spec question 3); until then, a soft square in its place; a
  download that fails shows "Sticker" with a download button, as spec 019's media do.
- **Animated stickers** move while on screen and stop off it; under reduced motion they show their first frame.
  A WhatsApp animated sticker made with Lottie plays when Android's Lottie library can read it; one it cannot read
  shows its first frame if it can be drawn, otherwise the "Sticker" label (TRD TR-7).
- **A tap** opens a sheet with "Add to favorites" or "Remove from favorites", and "View pack" when the same sticker
  is in one of the owner's packs. WhatsApp does not say which pack a sticker came from, so a sticker from a pack the
  owner does not have offers no "View pack".
- **A long press** is item 11's selection; a sticker can be replied to, reacted to, forwarded, starred and deleted
  there like any message.
- **A shared pack** shows as a card: the pack's name, its publisher, "{count} stickers", any caption, and a "View"
  button. "View" downloads the pack (a ring while it does) and opens the pack's screen with "Add to my stickers".
  It fails with "Couldn't open this sticker pack." and "Try again".

### Packs (F-STK-3; owner, intent questions 4 and 5)

- **A pack's screen:** the pack's name and publisher, "{count} stickers", and a 4-column grid; a tap on a sticker
  opens the same sheet as in the panel. For a shared pack, **"Add to my stickers"** (becomes "Added" once added);
  for the owner's own pack, **"Delete pack"**.
- **Manage** opens **Sticker packs**: the owner's packs in their order, each with its first sticker, name and count,
  and a drag handle (`drag_indicator`); dragging sets the order, kept on this phone (owner, intent question 4); new
  packs go to the end. A tap opens the pack's screen. An "Import" button opens the same menu as "+", without "Make a
  sticker".
- **Import from a link:** a dialog with a field for a signal.art sticker link and "Import". A link that is not a
  signal.art sticker link is refused before anything is fetched: "This isn't a signal.art sticker link."
- **Import a file:** Android's file picker for a `.wastickers` or `.zip` file (no storage permission). The core
  checks the file; one it cannot read is refused: "Couldn't import this file."
- **While importing,** a progress row in Sticker packs; then "Added sticker pack "{name}"" or "Couldn't add this
  sticker pack."; the panel shows the new pack without a refresh.
- **Delete pack:** a dialog "Delete "{name}"? Its stickers leave your sticker panel. Stickers you already sent stay
  in your chats." with **Delete** and **Cancel**. Favorites that came from it stay favorites.

### The maker (F-STK-4; owner, intent question 6)

- **"Make a sticker"** opens Android's photo picker for one photo (no storage permission). The maker shows it with a
  square crop the owner moves and sizes (the largest centred square to start), a switch **"Keep see-through parts"**
  when the photo has any (on), and an optional emoji field for up to three emoji the sticker is tagged with.
- **Buttons:** **"Add to favorites"**, and, when the maker was opened from a chat's panel, **"Send"**, which sends it
  in that chat (with the open reply) and adds it to favorites. "Add to favorites" ends with "Added to favorites".
  A sticker that cannot be made ends with "Couldn't make this sticker." and the maker stays open.
- **From the share sheet:** a second share entry, **"Make sticker"**, for a single picture shared from another app,
  opens the maker on it; it is built after item 15's share entry. It has no chat, so it ends with "Add to favorites"
  only, and the owner sends the sticker later from the panel (owner, spec question 6).

### Keyboard GIFs and stickers (F-CMP-12; owner, intent question 10)

- ZapFast tells the keyboard it also takes GIFs and WhatsApp stickers (a WebP the keyboard marks as a sticker), on
  top of item 13's JPEG, PNG and WebP pictures.
- **A GIF** from the keyboard is sent at once as a GIF: the phone turns it into the short looping video WhatsApp uses,
  and it goes as item 13's uploads do, with "Not sent" and Retry. A GIF the phone cannot turn shows a snackbar
  "Couldn't send this GIF." with **"Send as file"**, which sends it as a document as item 13 does.
- **A sticker** from the keyboard is sent at once as a sticker, made into WhatsApp's sticker shape by the core when it
  is not already.
- Any other picture still opens item 13's send preview.
- **A GIF picked in Gallery** goes as a GIF too, through item 13's send preview, where the HD switch does not apply
  (owner, spec question 1). Spec 028 gets a revision line pointing here.

### The quick bar's "+" (F-ACT-1; item 11's intent question 3)

- Item 11's quick reaction bar gets **"+"** after its six emoji, as DESIGN §8 draws it. It opens the Emoji tab alone
  as a sheet over the conversation, with search, Recent and skin tones; a tap reacts with that emoji and closes the
  sheet and the selection. Item 11's rules for the current reaction and for removing it stay as they are.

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
- **In the viewer,** pressing and holding the photo plays its clip (downloading it first, with a small ring) for as
  long as the press lasts, without sound (owner, spec question 7); letting go returns to the photo. A clip that cannot be downloaded
  shows "Couldn't load the motion." The viewer's hint under the photo reads "Hold to play".

### The core and the bridge

The fork change, in full, made in one fork pull request on top of item 13's (which adds the send id and the one
outcome event used below):

1. **Import an archive from a file the app hands over**, not only from the desktop's own file dialog.
2. **Readable results** for importing a pack (link or file) and adding a shared pack: success with the pack's name, or
   a kind of failure, in place of the desktop's English notice. The plan checks the other library actions (making a
   sticker into favorites, adding or removing a favorite, deleting a pack) and adds the same to any that has none.
3. **Sending a sticker, a GIF and a made sticker into a chat** takes item 13's send id and ends with item 13's one
   outcome event, so the conversation can show sending, sent and "Not sent" for it.
4. **Item 13's file send can mark a short MP4 as a GIF** (it loops, without sound), for keyboard GIFs and GIFs picked
   in Gallery (owner, spec question 1).

Nothing else in the core changes. These already exist and cross the bridge with this item: the sticker lists and
their emoji tags, sending a sticker, adding and removing favorites, removing from Recent, importing a signal.art link,
viewing and adding a shared pack, deleting a pack, making a sticker, GIF search and trending with the key, a GIF
tile's moving preview, sending a GIF, a motion photo's clip, the emoji list, and the messages' sticker, shared pack,
round video and motion photo details (today the bridge shows them as labels).

### What differs from the design

- The emoji category row has ten icons, with Symbols, where the mock has nine.
- "Powered by GIPHY" under the GIF search field; the mock has none.
- The pack's screen, Sticker packs, the maker, the key card, the sticker sheet, the shared pack card, a round video
  and a motion photo have no mock: their screenshots need the owner's approval (DESIGN §13).

## What will not change

- **The composer** (spec 018): typing, sending text, replies, edits and drafts; the mic and attach buttons (items 13
  and 14). The attach sheet keeps item 13's three buttons, with no Sticker (owner).
- **Spec 019's media bubbles and viewer**, apart from the round video and motion photo additions.
- **Notifications and the chat list** already have their words for a sticker (spec 015's previews, item 16's
  notifications): unchanged.
- **Not in this item:** making local packs and filing stickers into them, sending a whole pack, the core's list of
  stickers others sent, recording round videos, and sending motion photos. The PRD does not ask for them.
- **No new permission.** The photo and file pickers need none.

## Rules and edge cases

- **The real account.** Every sticker and GIF sent is real, and favorites and Recent change on the primary phone too.
  Hands-on runs send only in "You" and the contact chat the owner names for the run; one test sticker is favorited
  and removed afterwards; one test pack is imported and deleted at the end (owner, intent question 11).
- **Test data:** made-up stickers, packs and GIFs (DESIGN §12), and the fake core. No real sticker, GIF, query or
  key in fixtures, screenshots or logs.
- **Logs** never hold message text, search queries, the key, GIF addresses, sticker file names or pack names
  (F-SEC-8).
- **GIPHY limits:** a new GIPHY key is a beta key with a low hourly limit; when GIPHY answers that the limit is
  reached, the tab shows "GIPHY's limit for this key is reached. Try again later."
- **A favorite changed on the primary phone** shows in the panel when the core reports it, without a refresh.
- **The panel and accessibility:** emoji cells read their names ("grinning face"); sticker tiles read "Sticker" and
  their first emoji's name; GIF tiles read "GIF"; tabs and strip buttons read their names; a sticker message reads
  "Sticker" and its emoji, a round video "Video message, {length}", a motion photo "Photo with motion". At 200 % text
  nothing is clipped; the grids keep their columns and the labels wrap.
- **Large lists:** the emoji grid and GIF results scroll smoothly; moving tiles and stickers decode only while on
  screen.

## Alternatives considered

- **Android's ready-made emoji picker** (TRD §7.6): no search field and not DESIGN EmojiPanel's look. Rejected by the
  owner (intent question 3).
- **A GIPHY key built into the app:** anyone could take it from the public APK. Rejected by the owner (intent
  question 1).
- **Kotlin downloading GIF previews itself** (TRD §7.6): the core already downloads them through the proxy, so a
  second downloader would only repeat it. Rejected by the owner (spec question 2).
- **Keyboard GIFs through item 13's preview:** an extra step the panel does not have. Rejected by the owner (intent
  question 10).
- **Playing a motion photo's clip on a long press in the conversation** (F-MED-10's words): it clashes with item 11's
  selection. Rejected by the owner (intent question 7).

## Risks and limits

- **The fork change** rebuilds the core in CI, and it sits on top of item 13's fork change, so item 13's must be
  merged first.
- **Turning a GIF into a video on the phone** may fail for some GIFs; "Send as file" is the way out.
- **Lottie stickers** may not all play in Android's Lottie library (TRD TR-7); the plan checks made-up samples, and
  the hands-on run checks real ones received in the named chats.
- **APK size:** the Lottie library adds to an APK already near the 45 MB target (item 13's plan); the plan measures it.
- **Keyboard stickers:** a keyboard that offers its stickers as plain PNGs (not marked as stickers) sends them through
  item 13's preview as photos.
- **The build waits** for step 3a and for items 11, 13 and 15, which own the screens and pieces this item adds to.

## Acceptance criteria

| ID | When | Then | Checked by |
|---|---|---|---|
| AC-1 | The emoji button, then the keyboard button, then the message field | The panel opens at the keyboard's height on the last tab, the button turns to the keyboard; the keyboard comes back and the panel closes | UI test on the fake core |
| AC-2 | Each tab, in light and dark | Emoji, Stickers and GIFs match DESIGN EmojiPanel, StickerPanel and GifPanel, apart from "What differs from the design" | Screenshot tests |
| AC-3 | Back with the panel open; rotation with a search typed | Back closes the panel only; the tab, scroll and search are kept | UI test |
| AC-4 | Editing a message, then the GIFs tab | GIFs and Stickers are disabled with the words given | UI test |
| AC-5 | Tap an emoji with text selected; long press one with tones and pick a tone | The emoji replaces the selection; the tone is put in and shown for that emoji from then on | UI test; unit test |
| AC-6 | Search "heart", "HEA", "zzzz" | Matching emoji in one grid; the same for any case; "No emoji found" | Unit test |
| AC-7 | Use 40 emoji | Recent holds the last 32, newest first; kept after a restart | Unit test |
| AC-8 | The Stickers tab with recent, favorites and two packs, and empty | Strip and sections as described; the empty words | Screenshot tests; view model test |
| AC-9 | Tap a sticker with a reply open and text typed | It is sent as a reply, shows sending then sent, the reply closes, the text stays | View model test on the fake core |
| AC-10 | A sticker or GIF send that fails or is refused offline; then Retry | "Not sent" with Retry; Retry sends it again | View model test on the fake core |
| AC-11 | Long press a sticker in Recent; "Remove from Recent"; "Add to favorites" | The sheet's rows as described; the core is asked to remove or add | View model test on the fake core; hands-on |
| AC-12 | A favorite added on the primary phone | It shows in Favorites without a refresh | View model test on the fake core; hands-on |
| AC-13 | The GIFs tab with no key; a key saved; GIPHY refuses it | The key card; trending GIFs; "GIPHY didn't accept this key." with "Change key" | View model test on the fake core; hands-on |
| AC-14 | The key, wherever it goes | Encrypted on the phone; never in logcat, screenshots or the repository; the field shows only its last four | Unit test; hands-on log check |
| AC-15 | Type a GIF search, scroll to the end; offline; an error; nothing found; the hourly limit | Results after the pause, more on scrolling; the exact words for each | View model test on the fake core |
| AC-16 | GIF tiles and animated stickers on and off screen, and under reduced motion | They move only on screen; still under reduced motion | UI test |
| AC-17 | Tap a GIF | It is sent as a GIF and shows sending then sent | View model test on the fake core; hands-on |
| AC-18 | A received still sticker, an animated one, a Lottie one, one that cannot play, one still downloading | Bare stickers with the time pill; animated ones move; the fallbacks as described | Screenshot tests; UI test |
| AC-19 | Tap a received sticker that is in a pack, and one that is not | The sheet with favorites and "View pack", and without "View pack" | View model test on the fake core |
| AC-20 | A shared pack card, "View", "Add to my stickers"; a pack that fails | The pack's screen; "Added"; the new pack in the panel; "Couldn't open this sticker pack." | View model test on the fake core; hands-on with the owner's test pack |
| AC-21 | Import a signal.art link, a wrong link, a good file, a broken file | The pack added with its words; the refusal words before any fetch; "Couldn't import this file." | View model test on the fake core; fork tests; hands-on |
| AC-22 | Drag a pack; restart; delete a pack and confirm | The new order in the panel and kept; the pack gone, favorites from it kept | View model test; unit test; hands-on |
| AC-23 | Make a sticker with a crop, see-through parts and two emoji; Send; Add to favorites; a photo that fails | Sent in the chat and in favorites; "Added to favorites"; "Couldn't make this sticker." | View model test on the fake core; hands-on in "You" |
| AC-24 | Share one picture from another app to "Make sticker" | The maker opens on it | Hands-on |
| AC-25 | Insert a GIF, a sticker and a PNG from the keyboard; a GIF that cannot be turned | GIF and sticker sent at once; the PNG opens item 13's preview; "Couldn't send this GIF." with "Send as file" | UI test; hands-on with the phone's keyboard |
| AC-26 | The quick bar's "+", search, pick a tone | The emoji sheet; the reaction is sent and the selection ends | UI test on the fake core |
| AC-27 | A round video: tap, tap, play to the end, the corner button, start a voice note | Plays in the circle with sound and a ring; pauses; back to its first frame; the viewer; the round video stops | UI test; hands-on |
| AC-28 | A motion photo in the chat and in the viewer: hold, let go; a clip that fails | The "Motion" label; the clip plays while held and stops on release; "Couldn't load the motion." | UI test on the fake core; hands-on |
| AC-29 | TalkBack and 200 % text on the panel, the pack screens and the maker | Every control labelled as listed; nothing clipped | Hands-on checklist row |
| AC-30 | Any of the above in use | No query, key, GIF address, sticker or pack name in logcat | Hands-on checklist row (log check) |

## Concerns

- **The TRD differs here** (the owner makes TRD edits): §7.6 and the library line name Android's ready-made emoji
  picker (owner's answer, intent question 3, replaces it); §7.6 has Kotlin stream GIF previews (owner's answer, spec question 2, uses the core's).
- **The PRD and DESIGN differ here:** F-MED-10's long press in the conversation moves to the viewer (owner, intent
  question 7); DESIGN AttachSheet's Sticker button stays out (owner, item 13).
- **DESIGN's icon list** gains `backspace` for the Emoji tab's delete button (owner, spec question 8).
- **Spec 028 changes** (owner, spec question 1): its line "A GIF picked in Gallery goes as a document until item
  19" gets a revision line pointing here.
- **Everything this item draws lands on screens step 3a is reworking**, and next to pieces items 11, 13 and 15 add
  (the quick bar, "Not sent" and Retry, the share entry). Plan part 2, the screens, is written once step 3a merges;
  part 1 (the fork change, the bridge, the data and the rules) can be written now.

## Questions for the owner

1. **GIFs picked in Gallery.** Item 13 sends a GIF picked in Gallery as a document "until item 19". With the fork
   change able to send a GIF as a GIF, should a Gallery GIF go as a GIF from then on, through item 13's preview?
   Recommendation: yes; spec 028 gets a revision line.
   **Answer (owner, 2026-12-22):** yes.
2. **GIF previews.** The TRD has the app download each GIF tile's moving preview itself. The core already does it,
   through the proxy. Use the core's, and change the TRD line? Recommendation: yes.
   **Answer (owner, 2026-12-22):** yes.
3. **Downloading stickers.** Stickers are small. Download every sticker by itself when it scrolls into view, whatever
   the auto-download settings say, as WhatsApp does? Recommendation: yes.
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

## Revisions
