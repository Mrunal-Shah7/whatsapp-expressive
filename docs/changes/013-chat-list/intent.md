# Intent: the owner's chats, read-only, in the app's main shell

**Status:** Accepted (owner, 2026-12-12)
**Triage:** [TR-036](../../triage.md) · **Raised by:** Owner · **Written:** 2026-12-12 by Claude, with the owner
**From:** [PRD §9.2](../../../PRD.md#92-chat-list-chl) F-CHL-1, F-CHL-2, F-CHL-9, F-CHL-14; [PRD §8](../../../PRD.md#8-information-architecture-and-navigation) (Main, floating nav bar, navigation rules); [PRD §11.2](../../../PRD.md#112-chats); DESIGN §6, §10 and §11 "Chats" (`Chats`, `ChatsEmpty`); [module 02](../../system-review/02-chat-list-and-organization.md)
**Build order:** 7

## Problem

Once linked, ZapFast shows the owner nothing of their account. Change 007 ends on a placeholder Home: the word
"Chats", a connection banner, the sync card while history syncs, and an empty state that says chats come later. The
history the core has just synced sits in the archive, unseen.

- **No chats.** The core keeps the full chat list and sends it, with every later change to a chat and live typing,
  but none of it reaches the app: the bridge carries only the link, pairing, sync and account events.
- **No shell.** The PRD's main screen is four top-level destinations, Chats, Updates, Calls and Settings, under a
  floating nav bar, with back rules of its own (PRD §8). The app has one screen and no bar.
- **The connection is a banner, not a subtitle.** F-CHL-9 puts it under the title ("Connecting…", "Waiting for
  network", "Syncing 34%") with a ContainedLoadingIndicator, hidden when connected. Home shows a banner card.
- **No way to nudge the connection.** F-CHL-14: pulling the list down asks the core to reconnect. Today the owner
  can only wait for the service's own reconnects.

Most later items need this one: the conversation (item 9) opens from a chat row, and chat-list actions (17), search
(18), Updates (24), Calls (25) and Settings (28) all live in this shell.

## Proposed outcome

After linking, and on every later start, the owner lands on Chats and sees their real chats, newest first, pinned
on top, drawn as `docs/design/screens/Chats-{dark,light}.png` shows for the parts this item covers. The PRD's words:

> F-CHL-1: Flat list of chats sorted by last activity; pinned chats on top (up to WhatsApp's limit; the core
> enforces it).
>
> F-CHL-2: Each row shows the avatar (circle), name, last-message preview with a sender prefix in groups, time,
> unread badge, and icons for mute, pin, receipt status, disappearing messages and voice or media type. Typing and
> recording presence replaces the preview live.
>
> F-CHL-9: Show connection state in the top app bar's subtitle ("Connecting…", "Waiting for network", "Syncing 34%")
> with a ContainedLoadingIndicator. Hide it when connected.
>
> F-CHL-14: Pulling down on the chat list asks the core to reconnect (`Reconnect`) and shows an M3E LoadingIndicator
> while syncing.

And the shell from PRD §8: the floating nav bar with Chats, Updates, Calls and Settings, visible only on those four,
hiding on downward scroll and returning on upward scroll; back from another tab returns to Chats, back from Chats
leaves the app.

The owner would notice it by opening the app on the OnePlus: the same chats, in the same order, as the official app
on the primary phone, a new message moving its chat to the top within a moment, "typing…" showing while someone
types, and the subtitle telling the truth through airplane mode and back.

## Affected users and systems

- **Users:** the owner, reading their chat list on the phone where ZapFast is linked.
- **Modules:** 02 Chat list and organization (the screen); 10 Platform (the bridge and the navigation shell);
  01 Onboarding and linking (its placeholder Home is replaced; where the app opens after linking).
- **Outside systems:** WhatsApp's servers, through the core, as today. Nothing new is sent except `Reconnect`, which
  the service already sends.

## Constraints

- **Read-only.** Nothing in this item changes the account: no send, mark read, pin, mute, archive or delete.
  Selection, swipe, filters, search, the Archived row, the FAB menu and drafts are items 17 and 18.
- **Do not move the core** (`core/zapfast`) unless the item truly needs it: each move costs CI about an hour of core
  rebuild (owner, 2026-12-12). The core already emits what the list needs; the bridge is ours.
- **Privacy:** chat names, previews, numbers and JIDs never reach logs (PRD F-SEC-8). Screenshot tests and fixtures
  use the design mocks' sample names (DESIGN §12), never real chats.
- **Hands-on checks run on the owner's real account,** read-only, within CLAUDE.md's Safety rules. Screenshots of the
  real list stay out of the repository and the pull request.
- **Looks** from the PNGs and DESIGN.md (DESIGN §1.2), through `core:designsystem`; `feature:chats` never depends on
  `core:bridge` (TRD §6.2).
- **Machine:** one heavy build at a time (CLAUDE.md, "Resources and disk").

## Open questions

Answered by the owner on 2026-12-12 with the intent; the spec carries the answers: initials only; later items'
parts left off the screen; a tap does nothing until item 9; the other tabs are placeholders; archived chats left
out; drafts wait for item 17; the offline banner waits for item 29, an empty list gets a simple empty state now; no
Calls badge until item 25.

1. **Avatars.** The PNG shows initials on coloured circles. Real profile photos need the core's avatar fetch and an
   image loader. Initials only in this item, with photos later (which item)?
2. **Tapping a chat.** The conversation is item 9. Until then, does a tap do nothing, or open a placeholder?
3. **The other three tabs.** Updates, Calls and Settings come in items 24, 25 and 28. Show each as a placeholder
   ("Coming later") in the meantime?
4. **Parts of the Chats PNG that belong to later items:** the search bar (18), the filter row and the Archived row
   (17), the FAB (17), the camera button (F-CHL-13) and the overflow menu. Leave them off the screen until their
   item, or draw them disabled? Leaving them off means this item's screenshots differ from the PNG there, on purpose.
5. **Archived and locked chats.** Without the Archived row (item 17), are archived chats left out of the list, as
   WhatsApp does? Locked chats are hidden by the core already.
6. **Drafts.** The PNG shows "Draft: …" (F-CHL-10, item 17). The core sends drafts at start; show them now or in 17?
7. **The offline banner** on `ChatsEmpty` ("You're offline…") with the subtitle: in this item, or with item 29's
   empty and offline states? And the empty list (a new account with no chats yet): a simple empty state now?
8. **Calls badge** on the nav bar (missed calls) has no data until item 25: no badge until then?

## Revisions

None.
