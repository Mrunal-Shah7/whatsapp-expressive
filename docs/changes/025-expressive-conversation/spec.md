# Spec: the expressive conversation screen (overhaul step 3a)

**Status:** Draft
**Triage:** [TR-052](../../triage.md) · **Intent:** [intent.md](intent.md) · **Written:** 2026-12-22
**From:** [DESIGN.md](../../design/DESIGN.md) v1.1 §6 (buttons), §7 (motion and haptics), §8 (conversation top bar), §15;
[spec 020](../020-expressive-overhaul/spec.md), "The later changes"; [spec 023](../023-expressive-foundation/spec.md), whose
speeds, press shapes, screen transitions and sample host this change uses
**Modules:** [03 Conversation](../../system-review/03-conversation-and-messaging.md), [02 Chat
list](../../system-review/02-chat-list-and-organization.md), [10 Platform](../../system-review/10-platform.md)
**EGM review:** not run

<!-- Status becomes: Accepted (owner, YYYY-MM-DD) | Superseded by change NNN.
     EGM review becomes the result line written by the egm-gate skill, or: skipped (role, YYYY-MM-DD): reason.
     It must be one of those two before the status is Accepted.
     Behaviour as a user or caller sees it. How to build it belongs in plan.md. -->

## Summary

ZapFast is the owner's own WhatsApp client. Its conversation screen works but hardly moves. After this change new messages
rise into place, reactions pop each time they change, every button answers a press, the cards on the message box open and
close smoothly, a chat slides in from the side, and a failed message is felt. Nothing new can be done on the screen, and
at rest it looks as it does today.

## Words used here

- **Fast, default, slow:** DESIGN §7's three speeds. **Reduced motion:** the phone's "Remove animations" is on.
- **Press shape:** the shape a button springs to while a finger is on it.
- **Own / received message:** sent by the owner / by anyone else.
- **The message box:** the floating field at the bottom with its round button, which shows a mic, send, or save while
  editing. **A card:** the reply card, the edit card or the link preview on top of it.
- **The jump button:** the small round-cornered button that goes back to the newest message.
- **At the newest message:** the list is scrolled to its bottom, or so near that a new message scrolls it there today.
- **Not sent:** the state of an own message that failed (change 018).
- **The sample host:** the debug-only screen that shows real screens on made-up chats.

## What will change

### New messages rise into place

- A message that arrives or is sent while the owner is at the newest message slides up from the message box's edge into
  its place as it fades in, at the default speed. The older messages move up to make room at the same time. Today the list
  scrolls as one and the new bubble only fades in.
- An own message always does this, because sending scrolls to it, also from further up.
- The typing bubble in a group, a day's first date pill and a call or timer line move with it in the same way.
- Several messages arriving together rise together. None waits for another.
- **No rise:** opening a chat; older messages loading; coming back from the photo viewer; turning the phone; messages that
  arrived while the screen was not showing; a message that only changes (its ticks, an edit, "Not sent").
- When the owner has scrolled up, a received message still moves nothing. The jump button counts it, as today.

### Reactions pop on every change

- A reaction pill pops (from 60 % to full size, at the fast speed) whenever its reactions change while it is on screen: the
  first one, another person's, a changed one, one taken back while others stay. Today only the first pops, at the default
  speed.
- When the last reaction goes, the pill goes at once, as today.
- A change that happened off screen does not pop when the owner scrolls to it.

### Buttons answer a press

| Button | At rest → pressed |
|---|---|
| Back arrow (48 dp) | round → corner 12, as DESIGN §6 has for buttons in bars |
| Jump button (40 dp) | corner 12 → 8 |
| Send and save (56 dp) | the button shrinks to 92 % while held; its shape does not change |

All at the fast speed. The mic does not react: it does nothing until voice notes are built (item 14).

### Cards open and close smoothly

- A card grows out of the message box and fades in, at the default speed; its close button, sending or saving folds it back
  the same way. The box's upper corners change with it (28 → 8).
- Replying to another message while the card is open only changes its text. A link preview that finishes loading grows from
  its loading size to its full size.
- The messages above move with the card, so the newest one stays in view. The movement ends without a bounce: the text the
  owner is reading does not shake.
- The attach and camera buttons fade and make room for the text in the shared message box too. **The owner will not see
  this yet:** ZapFast hides them until sending media is built (item 13).

### Opening a chat and going back

- A chat slides in from the side as the list slides out, at the slow speed (DESIGN's shared X axis), and back is the
  reverse. In right-to-left languages it mirrors.
- The avatar still flies between the chat's row and the top bar.
- On Android 14 and later the chat follows the finger during the back gesture. Letting go early returns it; the typed
  text and the place in the chat are kept.
- The floating bottom bar fades out and in with this move. Today it vanishes at once.

### A failure is felt

- One "rejected" buzz (DESIGN §7) plays when ZapFast shows, in the open chat, that something failed: an own message turns to
  "Not sent"; a refused message comes back to the box; an edit is refused.
- Several failures at the same moment play one buzz. Opening a chat that already has "Not sent" messages, or turning the
  phone, plays nothing. A chat that is not on screen plays nothing.

### The top bar

It becomes Material's own top bar with a title and a subtitle, as DESIGN §8 names it. Its look stays: colour, corners,
height, avatar, online dot and texts.

### Documents

With the owner's word (questions 1 and 2), DESIGN gets: §6, the jump button's corners; §7, the send button's press, the cards
and the bottom bar's fade.

## What will not change

- **What can be done:** no button, menu, text or gesture is added or removed. Message actions stay item 11, on hold.
- **How fast things happen:** the text leaves the box and the message is sent at the tap. Motion never delays either.
- **The look at rest,** in every theme and contrast.
- **Haptics other than the failure buzz.** The tick when the mic turns into send, and send's confirm, stay as change 023
  left them.
- **The way between a photo and the viewer,** and between tabs (step 3b).
- **Swipe to reply and the long-press menu.**

## Rules and edge cases

- **Reduced motion:** nothing slides, pops, shrinks or springs; things change at once. The buzz still plays. Turning the
  setting on or off takes effect at once.
- **Touch feedback off:** no buzz.
- **Sending quickly, several times:** each message rises; a newer one never makes an earlier one jump or restart.
- **A chat's very first message** rises like any other.
- **A long message or a photo,** taller than the screen: it rises too, and ends where it does today.
- **Trying a failed message again** makes a new message (change 018), which rises.
- **A finger on the list** while a message arrives: the finger wins, as today.
- **The keyboard** opening or closing with a card: both move at once, and the newest message stays in view.
- **Closing a card and opening it again quickly** turns the movement round from where it is.
- **Leaving during a movement** (back, home, another chat) leaves nothing half-drawn on return.
- **200 % font:** the top bar grows as it does today, and cuts neither the name nor the status.
- **TalkBack** reads messages, cards and buttons as today, also during a movement.
- **Existing data:** none is touched.

## Alternatives considered

- **An own message that flies out of the message box and turns into its bubble.** Lively, but the text would have to change
  size and line breaks on the way, and it breaks with several lines, a card or the keyboard moving. DESIGN asks for a
  bubble from the bottom.
- **Several arriving messages one after another:** in a busy group the owner would wait for the last.
- **A press shape on the send button:** it already changes shape between mic and send. Two shape changes at once are hard
  to read, so it shrinks instead.
- **Letting the cards bounce** like other movements: the whole chat above would bounce with them.
- **A buzz for failures in chats that are not open:** that is a notification's job (item 16).

## Risks and limits

- **Scrolling or arriving messages could stutter** on the OnePlus. Measured before the merge (AC-11).
- **Too much movement** may tire in daily use. The owner sees recordings first, and any one of these can be dropped alone.
- **The rise may hide a scrolling mistake,** such as the list not ending at the newest message. Tests check the end
  position for every case above.
- **Pictures cannot show motion.** Tests check start, end and speed; how it feels is the owner's judgement.

## Acceptance criteria

| ID | When | Then | Checked by |
|---|---|---|---|
| AC-1 | At the newest message, one or three messages arrive; an own message is sent, also from further up | They rise from below and fade in at the default speed, together, and the list ends at the newest | Test on positions during and after |
| AC-2 | Each "No rise" case; a message arrives while scrolled up | Nothing rises; the place is kept | Test per case |
| AC-3 | A second reaction, a changed one, one taken back; a change off screen | The pill pops each time at the fast speed; no pop | Test |
| AC-4 | Back, jump, send and save are pressed, held and let go, and disabled | The table's shapes and size, at the fast speed; disabled stays at rest | Tests; screenshots pressed |
| AC-5 | A reply, edit or preview card opens, closes, changes, finishes loading; opens and closes quickly | It grows and folds at the default speed with no bounce; the newest message stays in view | Test on sizes over time |
| AC-6 | A chat is opened, left by the arrow and by the gesture; the gesture is let go early; right to left | The moves above; the typed text and place are kept; the avatar flies; the bottom bar fades | Test in the shell; recordings |
| AC-7 | A visible message turns to "Not sent"; two at once; a send and an edit are refused; the chat is opened with a failed message; the phone is turned; the chat is not visible | One buzz each; one; one each; none; none; none | Test |
| AC-8 | The top bar, at 100 % and 200 % font, every status, light, dark, AMOLED and raised contrast | It looks as before; nothing is cut | Existing screenshots, unchanged |
| AC-9 | Reduced motion is on | Every change is instant, and the buzz plays | Tests; recordings |
| AC-10 | The existing screenshots are compared | None differs | Screenshot tests |
| AC-11 | "You" is scrolled by the same script on the OnePlus, before and after, taking turns, six runs each | The average share of late frames is at most 2 percentage points higher | Run record |
| AC-12 | The recordings are ready: every motion above, at normal speed and with reduced motion, on made-up chats | The owner has watched and accepted them | The owner's word, in the build note |
| AC-13 | The owner's phone run | Typing, replying, opening and leaving a chat work as before; nothing is sent to anyone but "You" | Run record |

## Concerns

- **DESIGN does not cover** the jump button's corners, a press on the send button, the cards or the bottom bar's fade. This
  spec adds them (questions 1 and 2).
- **Spec 023 said** mic and send "keep their own morph and get no second press shape". Shrinking keeps to that, and it
  closes review 020's gap CP1 ("no press squish").
- **The intent said** the attach and camera buttons jump when typing starts. In the real app they are not shown yet; only
  the sample pictures have them.

## Questions for the owner

1. **The send button** shrinks slightly while held, and the jump button's corners go from 12 to 8. DESIGN §6 and §7 get a
   line for each. Agreed? Recommendation: yes.
   **Answer (owner, 2026-12-22):** Yes.
2. **The bottom bar** fades when a chat opens or closes, instead of vanishing, and DESIGN §7 gets the lines for it and for the
   cards. Agreed? Recommendation: yes.
   **Answer (owner, 2026-12-22):** Yes.
3. **The phone run** (AC-13) sends one or two test messages to the owner's own "You" chat, to see a real message rise.
   Agreed? Recommendation: yes.
   **Answer (owner, 2026-12-22):** Yes.

## Revisions

None.
