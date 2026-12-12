# Intent: reading a conversation

**Status:** Accepted (owner, 2026-12-12)
**Triage:** [TR-039](../../triage.md) · **Raised by:** Owner · **Written:** 2026-12-12 by Claude, with the owner
**From:** [PRD §9.3](../../../PRD.md#93-conversation-reading-cnv) F-CNV-1 to F-CNV-9, F-CNV-12, F-CNV-14;
[PRD §11.3](../../../PRD.md#113-conversation); [PRD §8](../../../PRD.md#8-information-architecture-and-navigation)
(Conversation under Chats, navigation rules); DESIGN §5.2 (`BubbleShape`), §8 (quote block, typing bubble), §11
"Conversation" (Conv, ConvGroup)
**Build order:** 9

<!-- Written while item 7 (read-only chat list, change 015) is being built, on the owner's decision of 2026-12-12
     to write the next item's documents during the current item's build. -->

## Problem

Once item 7 is merged, the owner can see their chats in ZapFast but cannot open one. Reading a message still means
picking up the primary phone. The chat list's rows lead nowhere: there is no conversation screen, no message
bubbles, no history, and nothing tells the people the owner talks to that their messages were read.

The core already has what such a screen needs. It keeps the archive of messages and loads a chat's messages a page
at a time (`LoadChat`), asks the phone for older history past the archive's start (`FetchOlder`), marks a chat read
and sends receipts (`MarkRead`), and reports presence and typing (`Presence`, `Typing`), edits and deletions
(`MessageDeleted`) as events. Each message carries its sender, time, delivery state (sent, delivered, read, played,
failed), quoted message, reactions, mentions and an edited flag (core `model.rs`, `Message`). None of it crosses the
bridge yet: the bridge passes only linking, sync and account events (`rust/zapfast-ffi/src/api.rs`).

The design for the screen exists (`docs/design/screens/Conv` and `ConvGroup`, dark and light), and item 4's design
system has the theme, type, shapes and motion the bubbles use.

## Proposed outcome

Tapping a chat in the chat list opens its conversation, and the owner can read it, back to its first message, as
the PRD describes. The PRD's words:

> F-CNV-1: Message bubbles: outgoing and incoming with distinct tonal colors, grouping of consecutive messages
> (shape changes by position in the group), timestamps, edited marker, and receipt ticks (sent, delivered, read,
> played).
>
> F-CNV-2: Render formatted text: \*bold\*, \_italic\_, \~strike\~, \`\`\`mono\`\`\`, inline \`code\`, bulleted and
> numbered lists, quotes, and mentions (tappable). Text direction is correct for RTL scripts and BiDi text. Links
> are tappable, and phone numbers and emails are detected.
>
> F-CNV-3: Quoted replies render inside the bubble; tapping one scrolls to the original and highlights it with a
> brief shape pulse.
>
> F-CNV-4: Reactions render as a pill under the bubble; tapping it shows who reacted.
>
> F-CNV-6: Infinite history: scrolling up loads archived pages, then requests older history from the phone (core
> `FetchOlder`). The phone-unavailable state is shown inline.
>
> F-CNV-7: Date separators float as sticky pills; there's an unread divider and a "jump to bottom" FAB with the
> unread count.
>
> F-CNV-8: System messages (group changes, disappearing timer changes, security code changes, missed calls) render
> as centered tonal chips.
>
> F-CNV-9: The top app bar shows the avatar, name, and presence ("online", "typing…", "last seen…"; core
> `Presence`). Tapping it opens Chat info. Actions: video call, voice call, overflow.
>
> F-CNV-12: Read receipts are sent when the chat is visible: the app is unlocked, in the foreground and showing that
> chat (core `MarkRead`), respecting the privacy setting. The same rule decides when a chat's notifications are
> suppressed.
>
> F-CNV-14: Deleted ("This message was deleted") and edited messages update in place, with an animation.

The build order gives item 9 F-CNV-1 to 9, 12 and 14, but hands F-CNV-3 and F-CNV-4 (quote tap and reactions) to item
11, F-CNV-5 (link previews) to item 10, and F-CNV-10 (pinned banner) to item 11. Where the line between them falls is
open question 1.

How the owner would notice:

- Tapping a chat row opens the conversation with the newest messages at the bottom; back returns to the chat list.
- Bubbles look like the design: incoming and outgoing colours, grouped runs with the shape changing by position,
  times, "edited", and ticks that move from sent to delivered to read while the screen is open.
- Formatted text, mentions, links, numbers and emails render as WhatsApp shows them, right-to-left text included.
- Scrolling up keeps loading older messages, from the archive and then from the phone, and says so in the list when
  the phone does not answer.
- Date pills stay at the top while their day scrolls past; an unread divider marks where new messages start; a
  "jump to bottom" button with the unread count appears when scrolled up.
- Group chats show sender names in stable colours, sender avatars on the last bubble of a run, and system chips.
- The top bar shows the contact's name, avatar and "online", "typing…" or "last seen…", live.
- Messages deleted or edited on another device change in place.
- The people the owner talks to see blue ticks once the owner has the chat open on screen, and not before.

## Affected users and systems

- **Users:** the owner, on Phone 2 (the OnePlus), reading their chats (PRD §4.1, §4.2).
- **Modules:** 03 Conversation and messaging (the conversation screen, its rendering rules, receipts and presence);
  02 Chat list and organization (opening a chat from a row, coming back to the list); 10 Platform (what the bridge
  passes from the core: a chat's messages and their updates, history paging, presence, typing, marking read).
- **Outside systems:** WhatsApp's servers and the primary phone (older history comes from the phone; read receipts
  and presence subscriptions go to WhatsApp and are seen by the other people in the chat).

## Constraints

- **Reading sends receipts to real people.** On the owner's real account, opening a chat tells its other members the
  messages were read. Hands-on checks open only the chats the owner names for that run (CLAUDE.md, Safety).
- Nothing is sent, reacted to, edited, deleted or forwarded by this item: the composer is item 10 and message
  actions are item 11.
- No message text, phone number, JID or name from a real chat goes into a file, log, doc, test fixture or
  screenshot (CLAUDE.md, Safety; PRD F-SEC-8). Fixtures and screenshots use the design mocks' sample names
  (DESIGN §12).
- Screens follow `docs/design/` and are built on item 4's `ZapTheme` and `core:designsystem` (experimental M3E APIs
  only through its wrappers); Conv and ConvGroup get Roborazzi images in dark and light that match the PNGs
  (DESIGN §13), for the parts this item builds.
- Feature modules never depend on `core:bridge`; screens see `core:model` types only (TRD §6.2). The conversation
  builds on item 7's repositories and navigation shell, and must not change how the chat list behaves.
- The core fork may need changes to expose what the bridge passes; those go by pull request inside the fork, as
  items 5 and 6 did.
- CI and automated UI tests use `FakeCoreBridge` only (TRD §10). Device tests run on the OnePlus only through
  `scripts/phone-tests.ps1`.
- PRD NFR performance targets for scrolling and opening a chat apply (PRD §12); the Baseline Profile and benchmarks
  are item 30's.

## Open questions

1. **Where item 9 stops and items 10, 11, 12, 14 and 20 begin.** The design shows link previews, photos, voice
   notes, polls, reactions, a pinned banner and the composer on the same screen. Proposed: item 9 shows existing
   quotes and reactions as they look in the design (display only), and leaves tapping them (scroll to the original,
   who reacted) to item 11; messages of a kind not built yet (photo, video, voice note, document, sticker, poll,
   location, contact card) show a plain placeholder bubble with the kind and any caption; a link's preview card
   waits for item 10; the pinned banner waits for item 11. Is that the line?
   **Answer (owner, 2026-12-12):** Yes, as proposed.
2. **The bottom of the screen before the composer exists (item 10).** Leave it empty, show the composer pill
   disabled, or show a short "Reply on your phone" note?
   **Answer (owner, 2026-12-12):** The composer pill, shown disabled.
3. **Top-bar actions whose screens do not exist yet.** Voice and video call (item 25), the overflow menu, and tapping
   the header for Chat info (item 21): hide them until their items, or show them doing nothing?
   **Answer (owner, 2026-12-12):** Hidden or not tappable until their items; the same for tapping a mention (question 5).
4. **Read receipts and the privacy setting.** F-CNV-12 says "respecting the privacy setting", and privacy settings
   are item 23. Until then, does ZapFast send read receipts (as the owner's account is set on the primary phone), or
   never send them?
   **Answer (owner, 2026-12-12):** Send them, following the account's setting on the primary phone.
5. **Tapping a mention.** F-CNV-2 makes mentions tappable; contact info is item 21. Does a tap do nothing until then,
   or is the mention just coloured and not tappable?
   **Answer (owner, 2026-12-12):** Not tappable until item 21; coloured only (with question 3).
6. **Tapping a phone number or email.** Open the dialer and the mail app (a system intent), or wait for later?
   **Answer (owner, 2026-12-12, at the spec):** A tap opens the dialer with the number filled in, or the mail app; nothing is sent.
7. **Presence subscriptions.** Showing "online" and "last seen" means asking WhatsApp for the contact's presence
   while the chat is open; the core does this when told which chat is open. Any objection, given the owner's own
   "last seen" privacy settings on the primary phone?
   **Answer (owner, 2026-12-12):** Show presence.
8. **The hands-on run.** It needs the owner's real chats on screen and sends read receipts. Which chats may be
   opened for it (for example one 1:1 chat and one group with people who know about ZapFast), and is one session
   after the screens are built the right plan?
   **Answer (owner, 2026-12-12, at the spec):** One session after the screens are built, in chats the owner names at its start.

## Revisions

None.
