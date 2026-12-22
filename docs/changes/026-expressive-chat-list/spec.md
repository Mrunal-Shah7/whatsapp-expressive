# Spec: the expressive chat list and tabs (overhaul step 3b)

**Status:** Accepted (owner, 2026-12-23)
**Triage:** [TR-053](../../triage.md) · **Intent:** [intent.md](intent.md) · **Written:** 2026-12-23
**From:** [DESIGN.md](../../design/DESIGN.md) v1.1 §4 (emphasized styles), §6 (chat row, nav bar), §7 (motion and
haptics), §15 (rows 9 and 30); [spec 020](../020-expressive-overhaul/spec.md), "The later changes"; [spec
015](../015-chat-list/spec.md) (what the list shows and its order); [spec
025](../025-expressive-conversation/spec.md) (opening a chat, the nav bar)

**Modules:** [02 Chat list](../../system-review/02-chat-list-and-organization.md), [10
Platform](../../system-review/10-platform.md)

**EGM review:** spec 2026-12-23: 1 blocker, 11 major, 3 nit (15 consolidated from 113 raw); 14 fixed, 1 contested (a chat
from further down fades in, as the owner was told), 1 escalated and answered by the owner (its fix counted), 0 declined

<!-- Status becomes: Accepted (owner, YYYY-MM-DD) | Superseded by change NNN.
     EGM review becomes the result line written by the egm-gate skill, or: skipped (role, YYYY-MM-DD): reason.
     It must be one of those two before the status is Accepted.
     Behaviour as a user or caller sees it. How to build it belongs in plan.md. -->

## Summary

The chat list of ZapFast, the owner's own WhatsApp client, works, but it does not show clearly which chats are unread,
and it does not move as the rest of the app now does. After this change unread chats have heavier names and times, a
row shrinks slightly while a finger is on it, a chat that gets a message glides to its new place, and the tabs fade
into each other. When the list is at its top, a chat that moves up is in view. It adds no new function.

## Words used here

- **Item n:** entry n of the [build order](../../README.md#build-order). **Step 3a:** the overhaul's change to the
  conversation, merged as change 025. **"You":** the owner's own chat with themself. **The OnePlus:** the phone ZapFast
  runs on. **The main phone:** the owner's other phone, with WhatsApp itself, on the same account.
- **Fast, default, slow:** DESIGN §7's three speeds. They are springs, so a movement may end with a slight bounce
  unless this spec says otherwise. **Reduced motion:** the phone's "Remove animations" is on.
- **Unread:** a chat whose row has a badge: a count, or the dot of a chat marked unread. A muted chat can be unread.
- **The order:** pinned chats first, the latest pinned on top; then the others by their last message, newest first
  (spec 015).
- **The tabs:** Chats, Updates, Calls and Settings. The last three are placeholders. **The nav bar:** the floating bar
  with them.
- **At its top:** the first row is in view, at least in part.
- **The subtitle:** the line under the title "Chats" that says, for example, "Syncing" or "Connecting".
- **Late frame:** a picture that the phone shows later than it should, seen as a stutter.
- **The compiled release build:** the release build, installed and then compiled as [testing.md](../../testing.md) says.
- **The sample host:** the debug-only screens on made-up chats (changes 023 and 025).

## What will change

### Unread chats stand out

- An unread chat's name and time are heavier: weight 700, where names have 560 and times 600 today. These are DESIGN
  §4's emphasized styles, with the size and line height of the plain ones, so the row keeps its height. Colours,
  preview, icons and badge do not change.
- Muted chats and chats marked unread by hand get the same. A muted chat is still told apart by its grey badge.
- Once the chat is read, on any device, name and time return to the normal weight at the moment the badge goes.
- Heavier text is a little wider, so a long name may end in "…" slightly earlier. The time is never cut.

### A row gives under the finger

- While a finger rests on a row, the row shrinks to 98 % at the fast speed, with the ripple. It springs back when the
  finger lifts or slides off.
- The row waits about a tenth of a second before it shows a press, ripple included, as Android's own lists do. If the
  finger starts to scroll before that, the row shows nothing; if after, it springs back. A quick tap still shows it.
- The place that takes the tap does not shrink. A long press still only shows the press; more comes with item 17.
- A tap opens the chat that was under the finger when it came down, or nothing. It never opens another one.

### Rows glide to their new place

- When the order changes while the list is on screen, rows glide to their new places at the default speed, without a
  bounce. A row that moves up covers the rows it passes.
- A chat that was out of view, or is new to the list, fades in at its place while the others make room. One that moves
  out of view or leaves the list goes, and the gap closes.
- A new preview, badge, tick or "typing…" changes in place and moves nothing.
- A change during a glide goes on from where the rows are, without a jump.
- **At once, without gliding:** the first list; the list on coming back to it from a chat, a tab, another app or the
  lock screen; and any change while the subtitle says "Syncing".

### Where the list stands

- **At its top, it stays at its top** after any change, with the whole first row in view. This holds whatever the
  cause: a chat goes above the first row, or the first row itself moves down or leaves. It also holds for changes while
  a chat, a tab or another app was open. If the first row was partly hidden, the list goes to its top at once, without
  a glide.
- Pinned rows stay first, so a chat that gets a message is in view as far as the pinned rows leave room.
- **Further down, it never follows a chat that moves.** The other rows stay, and only close or open the gap: rows above
  the change stay where they are. When the first
  chat in view is the one that moves or leaves, the gap closes at once, without a glide.
- **While the owner is scrolling, the app does not move the list.** A finger that only rests does not stop a change.
- **Coming back shows the new state from the first frame:** the new order, the normal weight of the chat just read, and
  the avatar flying to the chat's new row. The old order never flashes.
- The title and the nav bar stay as they are when the app moves the list.

### Tabs fade into each other

- Tapping another tab fades the old screen out while the new one fades in and grows from 92 % to full size, at the
  default speed. Going back to Chats, by the bar or by the back gesture, does the same.
- On Android 16 and later the change follows the finger during the back gesture, and letting go early keeps the tab
  open. On older versions it plays once the gesture ends, as in step 3a.
- The nav bar stays where it is. Its indicator, icons and haptic work as today.
- Tapping tabs quickly one after another ends on the last one, without waiting for the ones between.
- Opening a chat keeps step 3a's move.

### The sample host and the recordings

In the sample host, a chat on screen can get a message, a chat out of view can get one, an unread chat can be read, and
ten messages can come within a second. It never connects or reads a real chat, and only debug builds have it. The
motions are recorded as in step 3a: the owner is told first, the phone is offline meanwhile, and its settings are put
back. A debug build drops frames, so the recordings show what moves and where; how smooth it is, is judged on the
compiled release build.

### Documents

DESIGN gets, in its own `DESIGN: …` pull request: §7, that rows glide without a bounce and that tabs change at the
default speed; §4, weight 700 for `titleMediumEmphasized` and `labelMediumEmphasized`, otherwise as the plain styles.
The primary buttons will use the first of them too (step 3c).

## What will not change

- **What the list shows and its order** (spec 015).
- **What can be done:** no search, filter, archived row, button, swipe or selection is added; they are items 17, 18 and
  21.
- **The title, pull to reconnect, the subtitle and the empty state.**
- **The haptics:** nothing here adds one; a press and a glide play none.
- **Opening a chat and going back,** the flying avatar and the nav bar's fade (step 3a), and the way between a photo
  and the viewer.
- **The placeholders' contents.** Their real screens come with items 24, 25 and 28.

## Rules and edge cases

- **Reduced motion:** nothing glides, shrinks, grows or fades; changes are at once. Where the list stands is the same.
  Turning the setting on or off takes effect at once.
- **An empty list that gets its first chat,** and a last chat that leaves: the empty state and the list change as today.
- **The same chat gets several messages:** once it is on top, only its preview and badge change. A pinned chat that
  gets one does not move.
- **200 % font:** the time and the badge are shown in full; a long name may end in "…" earlier, as said above.
- **Raised contrast, light, dark and AMOLED:** the weights are the same in all.
- **TalkBack** reads rows as today; a row's description already says how many messages are unread.
- **Right to left:** nothing here has a direction.
- **Existing data:** none is touched.

## Alternatives considered

- **Heavier previews too,** as some mail apps have: with every line heavy, name and time would no longer stand out, and
  DESIGN names only those two.
- **A lighter weight for muted chats:** the owner still has messages to read there, and the grey badge already sets them
  apart.
- **A row that slides in from the screen's edge** when its chat was further down: it would cross the whole list too
  fast to follow.
- **Holding changes back while a finger is on the list:** a second, frozen order, for a case that is rare and harmless.
- **No glide when many chats move together:** after a reconnect messages come one by one, so a count would miss its own
  case. The owner judges ten quick messages on a recording instead (AC-10).
- **Always jumping to the top on a new message:** it would take the list away from under the owner's eyes.
- **Sliding tabs sideways:** DESIGN keeps the sideways move for going deeper, into a chat.

## Risks and limits

- **Scrolling or changing tabs could get slower.** Measured before the merge (AC-9). If a result is over its limit, the
  motion that costs the frames is simplified or dropped; if the app was over it before this change too, the owner
  decides.
- **Busy groups make rows move often.** They move today too; the glide shows where to. If the owner finds it tiring
  when trying the app, the glide is dropped and the rest stays.
- **A message that comes while the owner is scrolling at the top** can still land just above the edge, as today. One
  pull shows it.
- **Real chats cannot be made to move at will.** The real app is checked with one message the owner sends; the rest is
  seen on made-up chats.
- **Screenshots cannot show motion.** Tests check start, end and speed; how it feels is the owner's judgement.

## Acceptance criteria

| ID | When | Then | Checked by |
|---|---|---|---|
| AC-1 | A chat has a count, a dot, or a count while muted; it is then read | Name and time have weight 700, the rest as before; then the normal weight. The row's height never changes | Test; screenshots in light, dark, AMOLED and at 200 % font |
| AC-2 | A row is held, let go, slid off, tapped quickly; the finger scrolls before the press shows, and after | It shrinks to 98 % at the fast speed and springs back; before: nothing shows; after: it springs back and no chat opens. No haptic | Test on sizes over time |
| AC-3 | A chat on screen moves up, or is unpinned and moves down; one comes from out of view; one is new; one leaves; a second change comes during a glide | The rows glide at the default speed and never pass their place; the moving row covers the others; the new one fades in; no jump | Test on positions over time |
| AC-4 | The first list; coming back from a chat, a tab, another app; "Syncing"; a preview, badge or "typing…" changes | No row glides | Test per case |
| AC-5 | At its top (without and with pinned chats, and with the first row partly hidden): a chat gets a message, the first chat is unpinned, or leaves. Further down: a chat on screen, also the first visible one, gets a message. While scrolling: a chat gets a message | The whole first row is in view. The other rows stay, but for the gap. The app does not move the list | Test per case |
| AC-6 | A chat is opened for more than 5 seconds, gets an answer and is left | From the first frame the list is at its top with that chat in its new place and in the normal weight; the avatar flies there | Test in the whole app |
| AC-7 | A tab is tapped; Back returns to Chats; the gesture is let go early; tabs are tapped quickly | The old screen fades out and the new one fades in from 92 %, at the default speed; the tab stays open; the last tab wins; the nav bar does not move; Chats is where it was | Test in the whole app; recordings |
| AC-8 | The existing screenshots are compared | Only those with unread chats differ, only in the weight of names and times and where a long name ends; the owner accepts them | Screenshot tests; the owner's word |
| AC-9 | On the OnePlus, on compiled release builds: the chat list is scrolled three times with this change; tabs are changed three times before and after it | On average at most 1 % late frames while scrolling (PRD NFR-2), and at most 2 percentage points more in tab changes than before | Run record |
| AC-10 | The recordings are ready: row press, gliding rows (one, one from out of view, ten quickly), a chat read, tab changes; at normal speed and with reduced motion. The compiled release build is on the OnePlus | The owner has watched them, tried the app, and accepts | The owner's word, in the build note |
| AC-11 | In the real app, "You" is not pinned and not first; the owner sends it one message from the main phone while the list is open | The chat glides to its place in view. The unread chats already in the list are heavier. Scrolling, opening and tabs work as before | Run record |
| AC-12 | Reduced motion is on, or is switched while the list is open | Every change is instant, from then on; AC-5 still holds | Tests; recordings |
| AC-13 | A pressed row moves away, or its chat leaves the list, before the finger lifts | That chat opens, or nothing | Test |

## Concerns

- **DESIGN §7 puts every screen change at the slow speed.** The owner chose the default speed for tabs (question 1),
  and DESIGN will say so.
- **DESIGN §7 keeps fades under reduced motion.** Here changes are instant, as changes 023 and 025 already made them.
- **DESIGN does not cover** gliding rows. The owner agreed to a line for it (intent, question 1).
- **[The Chats picture](../../design/screens/Chats-dark.png)** shows unread names in the normal weight; DESIGN §4 and
  §14 already say that its text wins.

## Questions for the owner

1. **The tabs' speed.** Should tabs change at the default speed instead of DESIGN's slow one? DESIGN §7 would say so.
   Recommendation: yes; it is used all day, and slow could feel like lag.
   **Answer (owner, 2026-12-23):** Yes.
2. **A real message.** To see a real chat move, would the owner send one message to "You" from their main phone while
   the list is open on the OnePlus? Nothing is sent from the OnePlus. Recommendation: yes. **Answer (owner,
   2026-12-23):** Yes.
3. **From the review.** Drop the rule that nothing glides when more than five chats move together, and judge ten quick
   messages on a recording instead?
   **Answer (owner, 2026-12-23):** Yes ("Apply all 14").

## Revisions

- 2026-12-23: the EGM review's 14 fixes (owner-approved): one rule for where the list stands; coming back to it; the
  rule of five dropped; what a tap opens; the weights in numbers; how AC-9 is measured; AC-11 without the weight; terms
  and cases.
- 2026-12-23, from the plan's EGM review (owner, "Apply all 16"): further down, when the first chat in view moves, the
  gap closes at once.
