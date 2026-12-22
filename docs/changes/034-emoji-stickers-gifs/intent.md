# Intent: emoji, stickers and GIFs

**Status:** Accepted (owner, 2026-12-22)
**Triage:** [TR-061](../../triage.md) · **Raised by:** Owner · **Written:** 2026-12-22 by Claude, with the owner
**From:** [PRD §9.8](../../../PRD.md#98-emoji-stickers-and-gifs-stk) F-STK-1 to F-STK-6;
[PRD §9.6](../../../PRD.md#96-media-photos-videos-documents-med) F-MED-8, F-MED-10; the parts of F-CMP-12 and F-ACT-1
left to this item ([spec 028](../028-media-send/spec.md) question 11, item 11's intent
question 3, PR 69); [TRD §7.6](../../../TRD.md) and T-09; DESIGN §11 "EmojiPanel", "StickerPanel", "GifPanel" and the
expression panel row of the component table, `screens/EmojiPanel-*.png`, `screens/StickerPanel-*.png`,
`screens/GifPanel-*.png`
**Build order:** 19

<!-- Status becomes: Accepted (owner, YYYY-MM-DD) | Rejected (owner, date): reason | Superseded by change NNN.
     Why and for whom. No solution design, no file names. -->

## Problem

ZapFast can send only text, and soon photos, videos, documents and voice notes (items 13 and 14). It cannot send an
emoji except by the keyboard, and it cannot send a sticker or a GIF at all. The composer pill has no emoji button
(change 018 left it out for this item). A sticker someone sends shows as a grey "Sticker" label, not the sticker; a
shared sticker pack, a round video message and a motion photo's clip cannot be seen either: round videos stay
labelled, and a motion photo shows only its still picture.

The core already does the WhatsApp side of all of it, and the favorites and recents follow the phone:

- **Stickers:** send a WebP sticker with or without a quote, save one to favorites, take one out of Recent (here and
  on the phone), forget a saved one; the picker's lists (favorites, packs, recent, and stickers others sent, each with
  the emojis it is tagged with); favorites changed on the phone arrive here.
- **Packs:** import a pack from a signal.art link; view a pack shared in a chat and add it; send a whole pack; delete
  a pack; create a local pack and file stickers into it. Importing a `.wastickers` or zip archive exists only behind
  the desktop's own file dialog, so Android cannot reach it without a small change in the fork.
- **The sticker maker:** make a sticker from a picture with a crop, see-through pixels and tagged emojis, then keep it
  in favorites or send it. Choosing the picture is again the desktop's file dialog; Android picks its own and hands
  the core the file.
- **GIFs:** search GIPHY or list trending GIFs, page by page; download a result's moving preview for its tile; send
  one as WhatsApp's short looping video. GIPHY needs an API key: the desktop takes the owner's own key in its settings,
  or a key built into the app.
- **Round videos and motion photos:** a round video is an ordinary video the core marks as round; a motion photo's
  clip downloads on its own command.

None of these cross the bridge yet; the bridge lists every sticker and GIF command as not used and shows stickers,
packs and round videos as labels.

The PRD's words:

> **F-STK-1** (P0): A unified expression panel replaces the keyboard, with tabs for Emoji, GIFs and Stickers, a
> search field, and skin-tone variants for emoji.
>
> **F-STK-2** (P0): Stickers: recent, favorites, installed packs; animated WebP and supported Lottie stickers
> animate; tap to send (core `SendSticker`).
>
> **F-STK-3** (P1): Sticker pack management: view, import from URL/archive (core `ImportStickerUrl`,
> `AddStickerPack`), delete, reorder; preview a pack from a received sticker (core `ViewStickerPack`).
>
> **F-STK-4** (P1): Sticker maker: create a sticker from an image (core `MakeSticker`, picture edit), including from
> the share sheet.
>
> **F-STK-5** (P0): GIF search and trending (core `SearchGifs`); tap to send (core `SendGif`).
>
> **F-STK-6** (P1): Save a received sticker to favorites (core `SaveSticker`).
>
> **F-MED-8** (P1): Round video messages (video notes) play inside a circle shape, inline.
>
> **F-MED-10** (P1): Motion photos: play the embedded clip on long-press (core `DownloadMotion`).

Two other items left parts of their requirements here: item 13 (owner, spec 028 question 11) GIFs and stickers
inserted from the keyboard, and item 11 (owner, item 11's intent question 3, PR 69) the "+" on the quick reaction bar that opens the
full emoji picker.

## Proposed outcome

- **The expression panel.** An emoji button in the composer pill swaps the keyboard for a panel of the keyboard's
  height, with Emoji, GIFs and Stickers tabs at its foot and a search field at its top; the button turns into a
  keyboard button that brings the keyboard back.
- **Emoji.** Categories, a recent row, search by name, and skin tones on a long press; a tap puts the emoji into the
  message being typed.
- **Stickers.** Recent, favorites and each pack, with search by tagged emoji; a tap sends the sticker, replying when a
  reply is open. Animated stickers move, under the same rules as GIFs (only while on screen, still under reduced
  motion).
- **GIFs.** Trending GIFs when the field is empty, results as the owner types, more on scrolling; a tap sends the
  GIF.
- **Stickers in the conversation.** A received or sent sticker shows as the sticker itself, with no bubble, and
  animates; a shared pack shows as a card that opens its preview, where the owner can add it.
- **Keeping and making stickers.** A received sticker can go into favorites. Packs can be imported from a signal.art
  link or an archive, viewed, deleted and put in order. A sticker can be made from a photo, with a crop, and kept or
  sent.
- **The keyboard.** A GIF or sticker the keyboard inserts is sent as a GIF or a sticker.
- **Reactions.** The quick bar's "+" (item 11) opens the emoji picker to react with any emoji.
- **Round videos and motion photos.** A round video plays inside a circle in the conversation; a motion photo shows
  that it has a clip, and the clip plays on request.

The owner would notice it the first time they answer a friend's sticker with a sticker of their own, from ZapFast,
and see it on their phone a moment later.

## Affected users and systems

- **Users:** the owner, on the OnePlus Nord CE 4 and the Moto, writing in their chats.
- **Modules:** [04 Media, voice and expressions](../../system-review/04-media-voice-and-expressions.md) (the panel,
  stickers, packs, the maker, GIFs, round videos, motion photos), [03 Conversation and
  messaging](../../system-review/03-conversation-and-messaging.md) (the composer's emoji button, sticker bubbles, the
  quick bar's "+"), [10 Platform](../../system-review/10-platform.md) (the bridge's new commands, events and message
  kinds; the one fork change), [08 Notifications and system](../../system-review/08-notifications-and-system.md) (the
  sticker maker in the share sheet, if question 6 says so), [09 Settings](../../system-review/09-settings-privacy-and-security.md)
  (where the GIPHY key is kept and changed; item 28 owns the Settings screens).
- **Outside systems:** WhatsApp's servers and the owner's phone (every sticker and GIF sent is real; favorites and
  Recent change on the phone too); GIPHY, which sees each search and serves the GIFs, through the proxy set in
  F-SET-8 (PRD principle 2 allows GIF search and trending); signal.art, for pack links.

## Constraints

- **Documents now, build later** (owner, 2026-12-22): only the intent, spec and plan are written now. The plan has
  part 1 (fork, bridge, data and the non-screen work), written once the spec is accepted, and part 2 (the screens),
  written after overhaul step 3a (the conversation, TR-052, change 025, building now) merges, because the panel, the
  composer button and the sticker, round video and motion photo bubbles all sit in the conversation it reworks.
  Building happens in the owner's own Claude Code session.
- **Work in flight it meets** (2026-12-22):
  - **Item 11** (message actions, change 022, intent PR 69, spec PR 74, both open): its quick bar ships without "+";
    item 19 adds "+" and the picker behind it. Long press on a bubble is item 11's selection, so a motion photo's clip
    cannot also start on a long press in the conversation (question 7).
  - **Item 13** (media send, change 028): owns the attach sheet (three buttons, no Sticker, owner), the send preview
    and the upload queue; GIFs sent from the panel and keyboard GIFs go through the same sending path. Item 13 sends a
    GIF picked from Gallery as a document "until item 19": the spec says whether that changes.
  - **Item 14** (voice notes, change 029): shares the composer pill with the mic; the emoji button sits at the pill's
    other end.
  - **Item 15** (share and links, change 030): owns the share sheet entry; F-STK-4's "from the share sheet" either
    joins it or waits (question 6).
  - **Item 16** (notifications, change 031): already reads a sticker as "Sticker" in a notification; nothing changes.
  - **Item 18** (search and starred, change 033): already counts a round video under its Media scope.
  - **Items 20 and 21**, written in parallel today: no shared screens known; checked again in the spec.
  Item 19 does not edit those items' documents. Built one at a time, these are ordinary rebases.
- **One fork change, bundled** (CLAUDE.md "Resources and disk"): importing a sticker archive from a file the app
  chose. The spec checks every other command is reachable from the `core` feature and adds anything else it finds to
  the same fork pull request, so the core moves once. Reordering packs has no core command (the TRD lists it as not
  located in the core): question 4.
- **The design has no screens** for the pack preview, pack management, the sticker maker, a round video or a motion
  photo; their screenshots need the owner's approval instead of a match (DESIGN §13).
- **Lottie stickers:** TRD T-09 and TR-7 leave open whether WhatsApp's Lottie stickers play in the Android Lottie
  library; the spec checks samples and says what shows when one cannot play.
- **The real account.** Stickers and GIFs are sent only in chats the owner names for the run (CLAUDE.md "Safety");
  favorites and Recent changes show on the phone and are put back. CI and screenshot tests use `FakeCoreBridge` and
  DESIGN §12 sample data, with made-up stickers and GIFs, never real ones from a chat.
- **Secrets:** a GIPHY key never goes into the repository, logs, screenshots or a public build (question 1).
- Message text, search queries, sticker files and GIF addresses never go into logs (PRD F-SEC-8).
- **What must not change:** the composer's text, reply, edit and draft rules (change 018); the media bubbles and
  viewer (change 019) beyond the round video and motion photo additions; the layering rules (TRD §6.2).

## Open questions

For the owner, in one message. Each has a recommendation.

1. **The GIPHY key.** GIF search and trending need a GIPHY API key. The desktop takes the owner's own key, or a key
   built into the app. A key built into ZapFast's releases would sit in a public APK from a public repository, where
   anyone can take it. Ask for the owner's own key once, in the GIF tab the first time it opens, kept encrypted on the
   phone, with a Settings row to change it when item 28 builds Settings? Recommendation: yes; the GIF tab explains
   where to get a key, and the Emoji and Stickers tabs work without one.
   **Answer (owner, 2026-12-22):** yes.
2. **One change or two.** Item 19 is large: the panel with emoji, stickers and GIFs (P0), then packs, the maker,
   round videos and motion photos (P1). Keep it as one change, with the plan's parts keeping each pull request small?
   Recommendation: one change; the P1 parts share the sticker bubble, the panel and the fork change.
   **Answer (owner, 2026-12-22):** yes.
3. **The emoji picker.** The TRD names Android's ready-made emoji picker. It has categories, recents and skin tones,
   but no search field, and it does not look like DESIGN EmojiPanel. Draw ZapFast's own emoji grid as the mock shows,
   with search by emoji name from the core's emoji list? Recommendation: ZapFast's own grid, so the panel matches the
   mock and search works; the TRD line changes on your word.
   **Answer (owner, 2026-12-22):** yes.
4. **Pack order.** The core keeps no order for packs, so "reorder" (F-STK-3) has nothing to sync with. Keep the
   order on this phone only, set by dragging in pack management? Recommendation: yes; it needs no fork change.
   **Answer (owner, 2026-12-22):** yes.
5. **Archive import.** signal.art links import as they are. Importing a `.wastickers` or zip archive needs one small
   fork change. Include it? Recommendation: yes, in this item's one fork pull request.
   **Answer (owner, 2026-12-22):** yes.
6. **The maker from the share sheet.** F-STK-4 asks for making a sticker from a picture shared from another app. Item
   15 builds the share sheet entry. Add a second entry, "Make sticker", for a single picture, built after item 15?
   Recommendation: yes.
   **Answer (owner, 2026-12-22):** yes.
7. **Motion photos.** F-MED-10 plays the clip on a long press, but a long press on a bubble selects it (item 11).
   Show a small motion badge on the photo, and play the clip in the viewer on a long press there, or by a Motion
   button in the viewer? Recommendation: the badge in the conversation, and a long press in the viewer plays the clip
   while held.
   **Answer (owner, 2026-12-22):** yes.
8. **Round videos.** Play a round video when tapped, with sound, inside its circle, like other videos (no autoplay,
   F-MED-4)? Recommendation: yes; a second tap pauses, and the full-screen player opens from the circle's corner.
   **Answer (owner, 2026-12-22):** yes.
9. **A tap on a received sticker.** Open a small sheet with "Add to favorites" (or "Remove from favorites") and, when
   the sticker came from a known pack, "View pack"? Long press stays item 11's selection. Recommendation: yes.
   **Answer (owner, 2026-12-22):** yes.
10. **Keyboard GIFs and stickers.** Send a GIF or sticker the keyboard inserts at once, as a GIF or a sticker, without
    a preview, the way a tap in the panel sends? Recommendation: yes; a picture that is neither still goes to item 13's
    send preview.
    **Answer (owner, 2026-12-22):** yes.
11. **Hands-on chats.** Every sticker and GIF sent is real, and favorites and Recent change on the phone too. Which
    chats may the hands-on run use? Recommendation: send only in "You" and the contact chat you name for the run; add
    one test sticker to favorites and remove it afterwards; import one test pack and delete it at the end.
    **Answer (owner, 2026-12-22):** yes.

## Revisions

- 2026-12-22: the owner's answers recorded under each question (yes to every recommendation, the TRD
  line for the emoji picker included); accepted by the owner.
