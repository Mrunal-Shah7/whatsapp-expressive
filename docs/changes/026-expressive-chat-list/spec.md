# Spec: the expressive chat list and tabs (overhaul step 3b)

**Status:** Draft
**Triage:** [TR-053](../../triage.md) · **Intent:** [intent.md](intent.md) · **Written:** 2026-12-23
**From:** [DESIGN.md](../../design/DESIGN.md) v1.1 §4 (emphasized styles), §6 (chat row, nav bar), §7 (motion and
haptics), §15 (rows 9 and 30); [spec 020](../020-expressive-overhaul/spec.md), "The later changes"; [spec
015](../015-chat-list/spec.md) (what the list shows and its order); [spec 025](../025-expressive-conversation/spec.md)
(opening a chat, the nav bar) **Modules:** [02 Chat list](../../system-review/02-chat-list-and-organization.md), [10
Platform](../../system-review/10-platform.md)
**EGM review:** not run

<!-- Status becomes: Accepted (owner, YYYY-MM-DD) | Superseded by change NNN.
     EGM review becomes the result line written by the egm-gate skill, or: skipped (role, YYYY-MM-DD): reason.
     It must be one of those two before the status is Accepted.
     Behaviour as a user or caller sees it. How to build it belongs in plan.md. -->

## Summary

The chat list of ZapFast, the owner's own WhatsApp client, works but neither shows clearly which chats are unread nor
moves as the rest of the app now does. After this change unread chats have heavier names and times, a row gives a
little under the finger, a chat that gets a message glides to its new place, and the tabs fade into each other. A chat
that moves to the top is always in view. Nothing new can be done.

## Words used here

- **Item n:** entry n of the [build order](../../README.md#build-order). **Step 3a:** the overhaul's change to the
  conversation, merged as change 025. **"You":** the owner's own chat with themself. **The OnePlus:** the owner's phone.
- **Fast, default, slow:** DESIGN §7's three speeds. **Reduced motion:** the phone's "Remove animations" is on.
- **Unread:** a chat whose row has a badge: a count, or the dot of a chat marked unread. A muted chat can be unread.
- **The tabs:** Chats, Updates, Calls and Settings. The last three are placeholders. **The nav bar:** the floating bar
  with them.
- **At its top:** the list shows its first row, at least in part.
- **The compiled release build:** the release build, installed and then compiled as [testing.md](../../testing.md) says.
- **The sample host:** the debug-only screens on made-up chats (changes 023 and 025).

## What will change

### Unread chats stand out

- An unread chat's name and time are bold. Their size, line height and colours stay, so the row keeps its height; the
  time stays in the accent colour, as today. The preview, icons and badge do not change.
- Muted chats and chats marked unread by hand get the same. Their badge already says that they are muted.
- Once the chat is read, on any device, both turn regular at once, with the badge.
- A bold name is a little wider, so a long one may end in "…" one or two letters earlier.

### A row gives under the finger

- While a finger rests on a row, the row shrinks to 98 % at the fast speed, with today's ripple. It springs back when
  the finger lifts or slides off.
- A touch that turns into scrolling or pulling moves nothing: the row waits as long as Android's own lists do before it
  shows a press. A quick tap still shows it.
- The place that takes the tap does not shrink. A long press still does nothing more; that is item 17.

### Rows glide to their new place

- When a chat moves, because of a message, a pin or a read on another device, its row glides to its new place and the
  others make room at the same time, at the default speed. Nothing bounces.
- A row that moves passes over the others, not under them.
- A chat that was not on screen, because it is new or was further down, fades in at its place while the others make
  room. A chat that leaves the list fades out and the gap closes.
- Only a changed order moves rows. A new preview, badge, tick or "typing…" changes in place.
- **At once, without gliding:** the first list; whatever changed while the list was not on screen (another chat or tab
  was open, or the phone was locked); while the subtitle says "Syncing"; and when more than five chats come or move
  together, as after a reconnect.

### The newest chat stays in view

- When the list is at its top and a chat moves above the first row, the list stays at its top, so the chat is seen
  there. Today it can land above the edge, and nothing seems to happen.
- With pinned chats the first row stays, and the chat takes its place under them, in view as far as the pinned rows
  leave room.
- When the owner has scrolled further down, what is on screen stays where it is, except that a gap closes when a chat on
  screen moves away.
- A finger on the list wins: the list does not move under it.

### Tabs fade into each other

- Tapping another tab fades the old screen out while the new one fades in and grows from 92 % to full size. Going back
  to Chats, by the bar or by the back gesture, does the same. On Android 16 and later it follows the finger, and
  letting go early returns to the tab.
- It runs at the default speed (question 1).
- The nav bar stays where it is; its indicator, tick and icons work as today. Each tab keeps its place in its list.
- Tapping tabs quickly one after another ends on the last one, without waiting for the ones between.
- Opening a chat keeps step 3a's move.

### The sample host and the recordings

The sample host gains a message that moves a chat up, one that comes from off screen, and one that is read. It never
connects or reads a real chat, and only debug builds have it. The motions are recorded as in step 3a: the owner is told
first, the phone is offline meanwhile, and its settings are put back.

### Documents

DESIGN gets, in its own `DESIGN: …` pull request: §7, a line for rows that glide and for the row press's delay, and the
tabs' speed (question 1); §4, that the emphasized styles keep the size of the plain ones.

## What will not change

- **What the list shows and its order** (spec 015): which chats, their previews, ticks, badges and times.
- **What can be done:** no search, filter, archived row, button, swipe or selection is added; they are items 17, 18 and
  21.
- **The title, pull to reconnect, the subtitle and the empty state.**
- **The haptics:** the tick on a tab change stays the only one here.
- **Opening a chat and going back,** the flying avatar and the nav bar's fade (step 3a).
- **The placeholders' contents.** Their real screens come with items 24 to 28.

## Rules and edge cases

- **Reduced motion:** nothing glides, shrinks, grows or fades; changes are at once. The list still stays at its top.
  Turning the setting on or off takes effect at once.
- **Two chats get messages quickly after each other:** the second starts from where everything is, without a jump.
- **The chat being pressed moves away:** the tap opens the chat that was under the finger when it came down, not the
  one that has taken its place.
- **Opening a chat while rows glide,** or leaving the tab: on return the list is in its new order, with nothing
  half-way.
- **The way back from a chat that has moved:** the avatar flies to the chat's new row. If that is out of view, the chat
  just fades with the screen.
- **An empty list that gets its first chat,** and a last chat that leaves: the empty state and the list change as today.
- **The same chat gets several messages:** once it is on top, only its preview and badge change.
- **200 % font:** bold names and times cut nothing that is not cut today beyond the letters named above.
- **Raised contrast, light, dark and AMOLED:** the weights are the same in all.
- **TalkBack** reads rows as today; a row's description already says how many messages are unread.
- **Right to left:** nothing here has a direction.
- **Existing data:** none is touched.

## Alternatives considered

- **Bold previews too,** as some mail apps have: the list gets loud, and DESIGN names only the name and the time.
- **A softer weight for muted chats:** the owner still has messages to read there, and the grey badge already sets them
  apart.
- **A row that flies in from below the screen** when its chat was further down: it would cross every row in a fifth of a
  second.
- **Always jumping to the top on a new message:** it would take the list away from under the owner's eyes.
- **Sliding tabs sideways:** DESIGN keeps the sideways move for going deeper, into a chat.

## Risks and limits

- **Scrolling or changing tabs could get slower.** Measured on the compiled release build before the merge (AC-9).
- **Busy groups make rows move often.** They move today too; the glide shows where to. If it tires, it can be dropped
  alone.
- **The row's press waits a moment** (about a tenth of a second) before it shows, so that scrolling does not flicker.
- **Real chats cannot be made to move at will.** The real app is checked with one message the owner sends (question 2);
  the rest is seen on made-up chats.
- **Screenshots cannot show motion.** Tests check start, end and speed; how it feels is the owner's judgement.

## Acceptance criteria

| ID | When | Then | Checked by |
|---|---|---|---|
| AC-1 | A chat has a count, a dot, or a count while muted; it is then read | Name and time are bold, the rest as before; then regular. The row's height never changes | Test; screenshots in light, dark, AMOLED and at 200 % font |
| AC-2 | A row is held, let go, slid off, tapped quickly; the finger starts to scroll | It shrinks to 98 % at the fast speed and springs back; scrolling moves nothing; a tap opens the chat | Test on sizes over time |
| AC-3 | A chat on screen moves up; one comes from off screen; one is new; one leaves; two move quickly after each other | The rows glide at the default speed and never pass their place; the moved row is drawn on top; the others fade in or out | Test on positions over time |
| AC-4 | Each case under "At once, without gliding"; a preview, badge or "typing…" changes | No row glides | Test per case |
| AC-5 | At its top, without and with pinned chats, a chat gets a message; the same further down; the same with a finger on the list | The chat is in view; what is on screen stays, but for the closing gap; the finger wins | Test per case |
| AC-6 | A tab is tapped; Back returns to Chats; the gesture is let go early; tabs are tapped quickly | The fade at the default speed; the nav bar stays still; the last tab wins; each tab keeps its place | Test in the whole app; recordings |
| AC-7 | Reduced motion is on, or is switched while the list is open | Every change is instant, from then on | Tests; recordings |
| AC-8 | The existing screenshots are compared | Only those with unread chats differ, only in the weight of names and times; the owner accepts them | Screenshot tests; the owner's word |
| AC-9 | The chat list is scrolled and tabs are changed on the OnePlus, on the compiled release build, before and after this change | At most 1 % late frames while scrolling (PRD NFR-2); no more late frames in a tab change than before | Run record |
| AC-10 | The recordings are ready, and the compiled release build is on the OnePlus | The owner has watched them, tried the app, and accepts | The owner's word, in the build note |
| AC-11 | The real app is used with one message to "You" (question 2) | The chat glides to its place in view, bold, and turns regular once read; scrolling, opening and tabs work as before | Run record |
| AC-12 | Each remaining case under "Rules and edge cases" is tried | What this spec says happens | Test, or the phone run where a test cannot |

## Concerns

- **DESIGN §7 puts every screen change at the slow speed.** Tabs are changed often, and the owner compares with WhatsApp
  (TR-064). Question 1 asks for the default speed instead.
- **DESIGN does not cover** gliding rows. The owner agreed to a line for it (intent, question 1).
- **The Chats PNG** shows unread names in the regular weight; DESIGN §4 and §14 already say that its text wins.

## Questions for the owner

1. **The tabs' speed.** Should tabs change at the default speed instead of DESIGN's slow one? DESIGN §7 would say so.
   Recommendation: yes; it is used all day, and slow could feel like lag.
   **Answer (owner, 2026-12-23):** Yes.
2. **A real message.** To see a real chat move, would the owner send one message to "You" from their main phone while
   the list is open on the OnePlus? Nothing is sent from the OnePlus. Recommendation: yes.
   **Answer (owner, 2026-12-23):** Yes.

## Revisions

None.
