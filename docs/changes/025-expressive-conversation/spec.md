# Spec: the expressive conversation screen (overhaul step 3a)

**Status:** Accepted (owner, 2026-12-22)
**Triage:** [TR-052](../../triage.md) · **Intent:** [intent.md](intent.md) · **Written:** 2026-12-22
**From:** [DESIGN.md](../../design/DESIGN.md) v1.1 §6 (buttons), §7 (motion and haptics), §8 (conversation top bar), §15;
[spec 020](../020-expressive-overhaul/spec.md), "The later changes"; [spec 023](../023-expressive-foundation/spec.md), whose
speeds, press shapes, screen transitions and sample host this change uses
**Modules:** [03 Conversation](../../system-review/03-conversation-and-messaging.md), [02 Chat
list](../../system-review/02-chat-list-and-organization.md), [10 Platform](../../system-review/10-platform.md)
**EGM review:** spec 2026-12-22: 0 blocker, 7 major, 5 nit (12 consolidated from 87 raw); 12 fixed, 0 contested, 2
escalated and answered by the owner (their fixes counted), 0 declined (the raw suggestions the last stage rejected are in
its report)

<!-- Status becomes: Accepted (owner, YYYY-MM-DD) | Superseded by change NNN.
     EGM review becomes the result line written by the egm-gate skill, or: skipped (role, YYYY-MM-DD): reason.
     It must be one of those two before the status is Accepted.
     Behaviour as a user or caller sees it. How to build it belongs in plan.md. -->

## Summary

The conversation screen of ZapFast, the owner's own WhatsApp client, works but hardly moves. After this change new messages
rise into place, reactions pop when they change, the back, jump and send buttons answer a press as the others already do, and
the cards on the message box open and close smoothly. A chat moves in from the side, and the phone buzzes when a message
fails. It adds no new function, and at rest the screen looks as it does today.

## Words used here

- **Item n:** entry n of the [build order](../../README.md#build-order): 11 is message actions, 13 sending media, 14 voice
  notes, 16 notifications. **Step 3b:** the overhaul's change to the chat list, after this one (spec 020).
- **"You":** the owner's own chat with themself. **The OnePlus:** the owner's phone.
- **Fast, default, slow:** DESIGN §7's three speeds. They are springs, so movement may end with a slight bounce unless this
  spec says otherwise. **Reduced motion:** the phone's "Remove animations" is on.
- **Press shape:** the shape a button springs to while a finger is on it. Corner sizes are in dp, Android's unit of size; a
  smaller corner looks squarer.
- **Own message:** sent by the owner, from any device. **Received message:** sent by anyone else.
- **The message box:** the floating field at the bottom with its round button, which shows a mic, send, or save while
  editing. **A card:** the reply card, the edit card or the link preview on top of it.
- **The nav bar:** the floating bar with Chats, Updates, Calls and Settings.
- **The jump button:** the small round-cornered button that goes back to the newest message.
- **At the newest message:** the list is scrolled to its bottom, or so near that a new message scrolls it there today.
- **Not sent:** the state of an own message that failed ([change 018](../018-composer/spec.md)). **Refused:** a send, a retry
  or an edit that ZapFast or WhatsApp turns down; a refused text comes back to the box, with a line saying why.
- **The sample host:** the debug-only screen that shows real screens on made-up chats (change 023).

## What will change

### Nothing the owner is reading bounces

Whatever moves messages that are already on screen (a new message, a card, the keyboard) ends without a bounce. Only the new
message itself may settle with a slight one.

### New messages rise into place

- A message that arrives or is sent while the owner is at the newest message slides up from the message box's edge into
  its place as it fades in, at the default speed. The older messages move up to make room at the same time. Today the list
  scrolls as one and the new bubble only fades in.
- An own message sent while further up takes the list to the newest message as today, with no separate rise.
- The typing bubble in a group, a day's first date pill and a call or timer line rise in the same way.
- Several messages arriving together rise together. None waits for another.
- **No rise:** opening a chat; older messages loading; coming back from the photo viewer; turning the phone; messages that
  arrived while the screen was not showing, or that are first reached by scrolling; a message that only changes (its ticks,
  an edit, "Not sent").
- When the owner has scrolled up, a received message still moves nothing. The jump button counts it, as today.

### Reactions pop on every change

- A reaction pill pops (from 60 % to full size, at the fast speed) whenever its reactions change while it is on screen: the
  first one, another person's, a changed one, one taken back while others stay. Today only the first pops, at the default
  speed.
- When the last reaction goes, the pill goes at once, as today.
- A change that happened off screen does not pop when the owner scrolls to it.

### The back, jump and send buttons answer a press

| Button | At rest → pressed |
|---|---|
| Back arrow (48 dp) | round → corner 12, as DESIGN §6 has for buttons in bars |
| Jump button (40 dp) | corner 12 → 8 |
| Send and save (56 dp) | full size → 92 %; its shape does not change |

All at the fast speed. The mic does not react: it does nothing until voice notes are built (item 14).

### Cards open and close smoothly

- Today a card appears and vanishes at once. Now it grows out of the message box and fades in, at the default speed; its
  close button, sending or saving folds it back the same way. The box's upper corners change with it (28 → 8).
- Replying to another message while the card is open only changes its text. A link preview that finishes loading grows from
  its loading size to its full size.
- The messages above move with the card, as today, also when the owner has scrolled up. At the newest message, that one
  stays in view.

### Opening a chat and going back

- A chat moves in a short way from the side as it fades in, and the list moves out the same way and fades, at the slow
  speed. Going back is the reverse. This is the move the owner saw in change 023's recordings. In right-to-left languages it
  mirrors. Today the navigation library's own effect plays.
- The avatar still flies between the chat's row and the top bar.
- On Android 16 and later the chat moves with the finger during the back gesture. Letting go early returns it; the typed
  text and the place in the chat are kept. On older versions the same move plays once the gesture ends.
- The nav bar fades out as a chat opens, and takes no taps while it does. It fades back in only once the owner is back on
  the list, not during the gesture. Today it vanishes at once.

### A failure is felt

- One "rejected" buzz (DESIGN §7) plays when, in the chat that is open on screen, one of these is shown, and for nothing
  else:
  - an own message turns to "Not sent";
  - a send or a retry is refused;
  - an edit is refused or cannot be saved: no connection, or more than 15 minutes old.
- When ZapFast knows at the tap that it cannot send or save, only "rejected" plays, not the buzz that confirms a send.
- The message may be scrolled out of view: the chat being open counts. Failures shown together play one buzz.
- **No buzz:** messages that had already failed when the chat was opened or the owner came back to it, or that were left
  over from before ZapFast started; turning the phone; a chat that is not on screen.

### The top bar

It becomes Material's own top bar with a title and a subtitle, as DESIGN §8 names it, so that later items can add their
buttons to it. The owner sees no difference: colour, corners, height, avatar, online dot and texts stay. Where Material's
bar cannot look the same, also at 200 % font, today's bar stays.

### The sample host and the recordings

The sample host gains made-up arrivals, reactions, cards and a failure, and opening a chat from the list. As in change 023,
it never connects or reads a real chat, and only debug builds have it. Recordings are made as change 023 says: the owner is
told first, the phone is offline meanwhile, and its settings are put back.

### Documents

As the owner agreed (questions 1, 2 and 4), DESIGN gets, in its own `DESIGN: …` pull request: §6, the jump button's corners;
§7, the send button's press, the cards, no bounce for messages on screen, the nav bar's fade, the reaction pop on every
change, and refused sends and edits in the haptics table; §8, that today's conversation bar stays where Material's cannot
look the same.

## What will not change

- **What can be done:** no button, menu, text or gesture is added or removed. Message actions stay item 11, on hold.
- **How fast things happen:** the text leaves the box and the message is sent at the tap. Motion never delays either.
- **The look at rest,** in every theme and contrast.
- **The other haptics:** the tick when the mic turns into send, and the confirm on send and save, stay as change 023 left
  them, except that a refusal at the tap replaces the confirm.
- **The attach and camera buttons,** which ZapFast does not show yet: how they move comes with item 13.
- **The way between a photo and the viewer,** and between tabs (step 3b): each is its own step.
- **Swipe to reply and the long-press menu:** they already follow DESIGN, or are replaced by item 11.

## Rules and edge cases

- **Reduced motion:** nothing slides, pops, shrinks or springs; things change at once. The buzz still plays. Turning the
  setting on or off takes effect at once.
- **Touch feedback off:** no buzz.
- **Sending quickly, several times:** each message rises; a newer one never makes an earlier one jump or restart.
- **A chat's very first message** rises like any other.
- **A long message or a photo,** taller than the screen: it rises too, and ends where it does today.
- **Trying a failed message again** makes a new message (change 018), which rises.
- **A finger on the list** while a message arrives: the finger wins, as today.
- **Several reactions quickly after each other:** a change during a pop does not start it again.
- **A button that is switched off** does not answer a press.
- **The keyboard** opening or closing with a card: both move at once, and the newest message stays in view.
- **Closing a card and opening it again quickly** turns the movement round from where it is.
- **Leaving during a movement** (back, home, another chat) leaves nothing half-drawn on return.
- **200 % font:** the top bar grows as it does today, and cuts neither the name nor the status.
- **TalkBack** reads messages, cards and buttons as today, also during a movement.
- **Existing data:** none is touched.

## Alternatives considered

- **An own message that flies out of the message box and turns into its bubble:** the text would have to change size and
  line breaks on the way, and it breaks with several lines, a card or the keyboard moving. DESIGN asks for a bubble from
  the bottom.
- **Several arriving messages one after another:** in a busy group the owner would wait for the last.
- **A press shape on the send button:** it already changes shape between mic and send. A second shape could be taken for that
  one, so it shrinks instead.
- **Letting the cards bounce** like other movements: the whole chat above would bounce with them.
- **A full-width slide under the finger:** a new movement, when change 023 built one that the owner has accepted.
- **Following the finger on Android 14 and 15 too:** it needs a setting for the whole app, so every screen would change.
- **A buzz for failures in chats that are not open:** that is a notification's job (item 16).

## Risks and limits

- **Scrolling could get less smooth** on the OnePlus. Measured before the merge (AC-11): if the result is over the limit, six
  more runs each are added; if it is still over, the motion that costs the frames is simplified or dropped. Whether the
  motions themselves run smoothly is judged from the recordings.
- **Too much movement** may tire in daily use. The owner sees recordings first, and any one of these can be dropped alone.
- **The rise may hide a scrolling mistake,** such as the list not ending at the newest message. Tests check the end
  position (AC-1, AC-2, AC-5 and AC-14).
- **Screenshots cannot show motion.** Tests check start, end and speed; how it feels is the owner's judgement.

## Acceptance criteria

| ID | When | Then | Checked by |
|---|---|---|---|
| AC-1 | At the newest message, one or three messages arrive, or an own message is sent | They rise from below and fade in at the default speed, together; the older messages never pass their final place; the list ends at the newest | Test on positions during and after |
| AC-2 | Each "No rise" case; a message arrives while scrolled up; an own message is sent from further up | Nothing rises; the place is kept, or for the own message the list ends at the newest | Test per case |
| AC-3 | On screen, a second reaction comes, one changes, or one is taken back while others stay → the pill pops. The last one goes, or a change happened off screen → no pop | As said | Test |
| AC-4 | Back, jump, send and save are pressed, held and let go; pressed while switched off; the mic is pressed | The table's shapes and size, at the fast speed; at rest; at rest | Tests; screenshots pressed |
| AC-5 | A reply, edit or preview card opens, closes, changes, finishes loading; opens and closes quickly; opens while scrolled up | It grows and folds with the box's corners, at the default speed with no bounce; at the newest message that one stays in view | Test on sizes over time |
| AC-6 | A chat is opened, left by the arrow and by the gesture; the gesture is let go early; right to left | The short move from the side, and back; the typed text and place are kept; the avatar flies; the nav bar fades out without taking taps, and in only once back | Test in the whole app; recordings |
| AC-7 | In the open chat, a message turns to "Not sent", or a send, a retry or an edit is refused → one buzz. Two failures shown together → one buzz. Refused at the tap → "rejected" and no confirm. Each "No buzz" case; touch feedback off → none | As said | Test per case |
| AC-8 | The top bar, at 100 % and 200 % font, the statuses already pictured, light, dark, AMOLED and raised contrast | It looks as before; nothing is cut | Existing screenshots, unchanged |
| AC-9 | Reduced motion is on, or is switched while the chat is open | Every change is instant, from then on; the buzz plays | Tests; recordings |
| AC-10 | The existing screenshots are compared | None differs | Screenshot tests |
| AC-11 | "You" is scrolled by the same script on the OnePlus, before and after, taking turns, six runs each | The average share of late frames is at most 2 percentage points higher | Run record |
| AC-12 | The recordings are ready: every motion above, at normal speed and with reduced motion, on made-up chats | The owner has watched and accepted them, and has felt the failure buzz on the phone, from the sample host | The owner's word, in the build note |
| AC-13 | The phone run on the real app; one or two test messages are sent to "You", nothing to anyone else | Typing, sending, replying, opening and leaving a chat work as before | Run record |
| AC-14 | Each case under "Rules and edge cases", and the typing bubble, the date pill and a call line, is tried | What this spec says happens | Test, or the phone run where a test cannot |

## Concerns

- **DESIGN does not cover** the jump button's corners, a press on the send button, the cards, the nav bar's fade or movement
  without a bounce. This spec adds them, as the owner agreed.
- **Spec 023 said** mic and send "keep their own morph and get no second press shape". Shrinking keeps to that, and it
  closes the gap "no press squish" ([review 020](../020-expressive-overhaul/review.md), CP1).
- **The intent said** the attach and camera buttons jump when typing starts. They are not shown yet, so their movement moved to
  item 13 (question 4).

## Questions for the owner

1. **The send button** shrinks slightly while held, and the jump button's corners go from 12 to 8. DESIGN §6 and §7 get a
   line for each. Agreed? Recommendation: yes.
   **Answer (owner, 2026-12-22):** Yes.
2. **The bottom bar** (the nav bar) fades when a chat opens or closes, instead of vanishing, and DESIGN §7 gets the lines for it and for the
   cards. Agreed? Recommendation: yes.
   **Answer (owner, 2026-12-22):** Yes.
3. **The phone run** (AC-13) sends one or two test messages to the owner's own "You" chat, to see a real message rise.
   Agreed? Recommendation: yes.
   **Answer (owner, 2026-12-22):** Yes.
4. **From the review.** The attach and camera buttons' movement comes with item 13 instead; and today's top bar stays where
   Material's cannot look the same, with DESIGN §8 saying so?
   **Answer (owner, 2026-12-22):** Yes to both ("Apply all 12").

## Revisions

- 2026-12-22: the EGM review's 12 fixes (owner-approved): no bounce for messages on screen; which failures buzz; the back
  gesture from Android 16; the attach and camera buttons to item 13; the top bar's way out; the sample host; what a failed
  measurement means; terms, cases and AC-14.
