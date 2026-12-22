# Intent: sharing into ZapFast, WhatsApp links and launcher shortcuts

**Status:** Accepted (owner, 2026-12-22)
**Triage:** [TR-057](../../triage.md) · **Raised by:** Owner · **Written:** 2026-12-22 by Claude, with the owner
**From:** [PRD §9.18](../../../PRD.md#918-android-system-integration-sys) F-SYS-2, F-SYS-3, F-SYS-4;
[PRD §9.10](../../../PRD.md#910-groups-grp) F-GRP-5 (opening `chat.whatsapp.com` links); [TRD §7.7](../../../TRD.md#77-share-target-and-deep-links-f-sys-23);
DESIGN §11 "ShareTarget" and "InvitePreview", `screens/ShareTarget-*.png`, `screens/InvitePreview-*.png`
**Build order:** 15

<!-- Status becomes: Accepted (owner, YYYY-MM-DD) | Rejected (owner, date): reason | Superseded by change NNN.
     Why and for whom. No solution design, no file names. -->

## Problem

ZapFast cannot be reached from the rest of the phone. It does not appear in Android's share sheet, so a photo, a
link or a file from another app still has to go through the primary phone. A `wa.me` link, a `whatsapp://send`
link or a group invite link (`chat.whatsapp.com`) opened in a browser or another app offers no ZapFast choice. And
the launcher has no shortcuts to the chats the owner opens most, so every chat starts from the chat list.

The core already does the WhatsApp side of all three. It reads a chat and its starting text from a `wa.me`,
`api.whatsapp.com/send` or `whatsapp://send?phone=` link (`target::parse`), creates a chat before its first message
(`EnsureChat`), checks whether a number is on WhatsApp (used by `NewContact`), and previews and joins the group
behind an invite code (`PreviewInvite`, `JoinInvite`). None of these cross the bridge yet. Sending what was shared
needs item 13's send commands, which are being written now.

The PRD's words:

> **F-SYS-2** (P0): **Share target**: receive text, links, images, videos and files from other apps, pick chats
> (multi-select), optionally add a caption, then send. Direct Share targets show recent chats.
>
> **F-SYS-3** (P1): Handle `https://wa.me/<number>`, `whatsapp://send?phone=`, and `chat.whatsapp.com/<code>` links
> (user picks ZapFast in the chooser).
>
> **F-SYS-4** (P1): Launcher shortcuts for the top 4 chats (dynamic shortcuts).

## Proposed outcome

- **Sharing in.** From any app's share sheet the owner picks ZapFast, sees what is being shared, picks one or more
  chats (recent chats first, with search), adds an optional caption and sends. Text and links, photos, videos and
  files all work. Recent chats also appear directly in Android's share sheet (Direct Share), so one tap picks the
  chat. With one chat picked, a tap on a shared photo or video opens item 13's send preview for HD or a crop.
  After sending, the owner stays in the app they shared from and sees a short "Sent".
- **WhatsApp links.** Opening a `wa.me/<number>` or `whatsapp://send?phone=` link and choosing ZapFast opens that
  chat, with the link's text (if any) waiting in the composer and never sent by itself; a draft the chat
  already has is kept and the link's text is dropped. A number that is not on
  WhatsApp gets a plain message instead of an empty chat. Back from the chat goes to the chat list.
- **Invite links.** Opening a `chat.whatsapp.com/<code>` link and choosing ZapFast shows the group's preview (name,
  member count, description) with Cancel and Join group.
- **Launcher shortcuts.** Long-pressing the ZapFast icon shows the owner's top four chats; each opens that chat with
  the chat list beneath it. They are the chat list's first four (pinned first, archived left out), and the same
  list feeds Direct Share; item 16 reuses it for notifications.

The owner would notice it the first time they share a screenshot from the gallery straight into their "You" chat
without opening ZapFast first.

## Affected users and systems

- **Users:** the owner, on the OnePlus Nord CE 4 and the Moto, sharing from other apps, opening links, and starting
  chats from the launcher.
- **Modules:** [08 Notifications and system](../../system-review/08-notifications-and-system.md) (the share target,
  the links, the shortcuts), [02 Chat list](../../system-review/02-chat-list-and-organization.md) (which chats are
  recent or top), [03 Conversation](../../system-review/03-conversation-and-messaging.md) (opening a chat from outside,
  text waiting in the composer), [04 Media](../../system-review/04-media-voice-and-expressions.md) (sending shared
  files through item 13's path), [05 Chat info and groups](../../system-review/05-chat-info-groups-and-contacts.md)
  (the invite preview), [10 Platform](../../system-review/10-platform.md) (the bridge's new commands and events).
- **Outside systems:** WhatsApp's servers (what is shared is sent to real people; a join adds the account to a real
  group; a number check asks WhatsApp); Android's share sheet, link chooser and launcher; the apps that share in.

## Constraints

- **Documents now, build later** (owner, 2026-12-22): only the intent, spec and plan are written now. The build
  waits until the Material 3 Expressive overhaul steps it builds on have merged, and until item 13 has merged,
  because sharing photos, videos and files sends them through item 13's send commands, file copies and upload
  progress (build order: item 15 needs 13). The plan is written once item 13's spec and plan are agreed, so it
  builds on them rather than guessing.
- **Work in flight it meets** (2026-12-22): step 2b (colours, PR 49) and step 3a (conversation and composer, TR-052)
  in the owner's own session; item 13 (TR-055, change 028) and item 14 (voice notes) in other threads. Item 15
  shares with them the app's manifest (13 and 14 may add entries there), the start-up activity and navigation
  (opening a chat from outside), the bridge's command and event list (13 and 14 add commands too), and the
  composer (text waiting from a link; 3a, 13 and 14 all change it). It does not depend on item 14. Built one at a
  time after them, these are ordinary rebases, not design clashes.
- **Sending and joining reach real people.** Every hands-on share runs only in chats the owner names for that run,
  starting with "You"; a hands-on join only with an invite link to a group the owner names (CLAUDE.md "Safety").
  CI and screenshot tests use `FakeCoreBridge` and DESIGN §12 sample data only.
- **Nothing is sent by itself.** A link's text waits in the composer (TRD §7.7); a share is sent only by the send
  button.
- **What must not change:** the chat list, the conversation and the composer as items 7 to 13 and the overhaul
  leave them; the layering rules (TRD §6.2); no new permission unless the spec names it and the owner agrees (none
  is expected: receiving shares, links and publishing shortcuts need none).
- **Locked chats** (F-SEC-3, item 23) are never offered as shortcuts or share targets. Locking is not built yet, so
  item 23 must remove a chat's shortcuts when it is locked; this change only keeps that possible.
- Bundle any fork change into one fork pull request and move the core once. None is expected: the commands above
  are in the core's `core` feature today; the spec confirms the number check can be used on its own.
- Shared content, numbers from links and invite codes never go into logs, fixtures, screenshots or commits
  (PRD F-SEC-8).

## Open questions

For the owner, in one message. Each has a recommendation.

1. **Invite links.** F-GRP-5 (build-order item 22, groups) also covers opening `chat.whatsapp.com` links. Handle
   them here with the preview sheet and Join group (the core does both, and the InvitePreview mock exists), or leave
   them all to item 22? Recommendation: here, so all three kinds of link arrive together; item 22 then adds only the
   group-side invite tools.
   **Answer (owner, 2026-12-22):** here.
2. **Direct Share.** Showing recent chats in Android's share sheet needs the app to publish chat shortcuts, which
   item 16 (notifications, F-NOT-7) also needs. Publish them in this item, and let item 16 reuse them? Or leave
   Direct Share to item 16? Recommendation: publish them here; the launcher shortcuts need the same list.
   **Answer (owner, 2026-12-22):** yes, publish them here; item 16 reuses them.
3. **Which chats are the top four** for the launcher (and Direct Share)? Recommendation: the chat list's own order,
   pinned first and then most recent, leaving out archived chats.
   **Answer (owner, 2026-12-22):** yes.
4. **Shared photos and videos.** The ShareTarget mock has one caption for the whole share. Use that simple sheet
   (photos and videos at standard quality, files as documents, the caption on the first item), or send everything
   through item 13's full send preview (crop and rotate, HD, a caption per item)? Recommendation: the simple sheet,
   with a tap on the shared item opening item 13's preview when one chat is picked, for HD or a crop.
   **Answer (owner, 2026-12-22):** yes.
5. **After sending a share.** Stay in the app the owner shared from (the sheet just closes), or open the chat when
   one chat was picked? Recommendation: stay where they were, with a short "Sent" message; the mock is a sheet over
   the other app.
   **Answer (owner, 2026-12-22):** yes.
6. **A link's text and an existing draft.** If the chat already has a draft and the `wa.me` link carries text,
   which wins? Recommendation: the draft is kept and the link's text is not added, so nothing the owner wrote is
   lost.
   **Answer (owner, 2026-12-22):** yes.
7. **Hands-on chats.** Which chats may the hands-on run share into, besides "You"? And may it join one group by an
   invite link (say, a test group the owner makes)? Recommendation: "You", one contact chat you name, and a test
   group you make for the join.
   **Answer (owner, 2026-12-22):** the same contact chat named for item 13 (not written here, CLAUDE.md
   "Test data"), plus "You" and a test group the owner makes for the join (owner, 2026-12-22, with the acceptance).

## Revisions

- 2026-12-22: the owner's answers recorded under each question; the outcome now says Direct Share and the
  launcher use one list of chats.
- 2026-12-22: accepted by the owner, with hands-on runs in "You", the named contact chat and a test group the owner
  makes for the join.
