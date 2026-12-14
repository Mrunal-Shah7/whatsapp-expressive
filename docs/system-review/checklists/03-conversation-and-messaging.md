# Conversation and messaging checklist

_2026-12-13; writing text added 2026-12-14 (change 018). Reading and writing a conversation, about 25 minutes.
Last run: 2026-12-14 (change 018), CNV-01, 02, 09 to 13 passed; CNV-14 not run (see its build note)._

**Build and data.** A debug build on the OnePlus, linked to the owner's account and connected. Only chats the
owner names for the run; send, reply and edit only there, never to or in front of other people.

**Settings to put back.** None.

**Clean-up.** Delete the messages the run sent, on the phone, in the named chats; clear any draft left.

| ID | Who | Do | Expect | Review |
|---|---|---|---|---|
| CNV-01 | P | On Chats, tap a named chat's row | The conversation opens at its newest message; the nav bar is gone; the composer shows "Message" and the mic | How it works |
| CNV-02 | P | Long-press a chat row, then a bubble | The row does nothing; the bubble opens a menu with Reply (and Edit on an own recent text) | Rules: reply and edit |
| CNV-03 | P | Scroll up past one screen | The jump button shows; tapping it returns to the newest message | Rules |
| CNV-04 | P | Keep scrolling up | Older pages load without a stall; day pills read "Today", "Yesterday", weekdays, then dates | Rules |
| CNV-05 | P | Reach the archive's start | "Loading older messages from your phone…", then older messages or "This is the beginning of the chat history on this device" | Rules: the primary phone is asked |
| CNV-06 | P | Open a named chat with unread messages | It opens at "n unread messages"; the chat list's count clears | Rules: marked read |
| CNV-07 | P | Open a named group | Members line, sender names and avatars on runs | How it works |
| CNV-08 | P | Press Back | Chats, at the same scroll position | How it works |
| CNV-09 | P | Type a line and tap send | The button morphed to send; the message shows at the bottom with the clock, then one tick | Rules: send |
| CNV-10 | P | Swipe a bubble right; type; send | "Replying to …" docks; the sent message quotes it | Rules: reply |
| CNV-11 | P | Long-press the message just sent, Edit, change it, tap the check | The text is replaced and marked edited; the earlier field text comes back | Rules: edit |
| CNV-12 | P | Type part of a line; press Back | Chats shows "Draft:" with the line; reopening the chat shows it in the field | Rules: drafts |
| CNV-13 | P | Type a web link | After half a second its card shows; sent, the card shows above the text | How it works: link previews |
| CNV-14 | P | Turn on airplane mode, send a line, turn it off | The line waits with its clock, then sends in order when the link is back | How it works: outbox |

## YOU

| ID | Why Claude cannot | What the owner does |
|---|---|---|
| CNV-Y1 | Needs a message sent to the open chat by someone else | While a named chat is open on ZapFast, have a message sent to it: it slides in and is marked read |
