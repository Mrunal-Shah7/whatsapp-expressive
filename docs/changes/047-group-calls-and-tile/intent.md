# Intent: group calls and the Quick Settings tile

**Status:** Accepted (owner, 2026-12-24)
**Triage:** [TR-075](../../triage.md) · **Raised by:** Owner · **Written:** 2026-12-24 by Claude, with the owner
**From:** [PRD §9.13](../../../PRD.md#913-calls-cal) F-CAL-9; [PRD §9.18](../../../PRD.md#918-android-system-integration-sys)
F-SYS-6; [PRD §11.6](../../../PRD.md#116-calls); [TRD §7.10](../../../TRD.md#710-calls-f-cal-), T-13, T-14; DESIGN §11
"VoiceCall" (its add-person button), "VideoCall", "GroupInfo" (its Voice and Video buttons);
[spec 040](../040-voice-calls/spec.md) (voice calls, accepted) and intent 042 (video
calls, draft, PR 108)
**Build order:** 31

<!-- Status becomes: Accepted (owner, YYYY-MM-DD) | Rejected (owner, date): reason | Superseded by change NNN.
     Why and for whom. No solution design, no file names. -->

## Problem

Two P2 extras are left in the build order, and nothing in ZapFast does either.

**Group calls.** Once items 25 and 26 are built, ZapFast places, rings for and answers 1:1 voice and video calls, but
a group call only shows a quiet notice, "Group voice call · answer on your phone", with no ringing screen and no
Answer button (spec 040, intent question 4 and "Calls that ring on the phone only"). A group's conversation and its
Group info have no call buttons (item 22 left Voice and Video for this item), the Calls tab lists past group calls
but cannot call a group back, and a `call.whatsapp.com` link is not opened (item 15 left call links here). So for
every group call the owner still picks up the primary phone.

The core can do it. It starts a call in a group, which rings the group's current members (`StartCall` with a group
chat), rings for and answers incoming group calls, joins a call link by its token (`JoinCallLink`), keeps the call's
roster (who rang, who has joined, who was only asked, whose camera picture is arriving) and sends each person's video
picture tagged with who it is from. The desktop app marks this as an experiment: "a three-person test carried audio
every way and video both ways, though our video froze every few seconds without video FEC in group calls." WhatsApp
may also refuse a group call started from a linked device for some accounts (the core's "group call not enabled"
refusal, with its own words: ask someone in the group to call, and answer here). Item 25's fork change turns group
calls off in the core's Android build, and its bridge carries only whether a call is a group call: no roster, no
caller, no call-link flag, and no per-person video.

**The Quick Settings tile.** The owner can see whether ZapFast is connected only in its silent connection notification
or by opening the app. Android's Quick Settings panel, one swipe away, has no ZapFast tile.

The PRD's words:

> **F-CAL-9** (P2): Group calls: join and receive, marked "experimental", matching the core's status.
>
> **F-SYS-6** (P2): Quick Settings tile: "ZapFast connection" status that opens the app.

The Updates empty state (F-UPD-4), which this item once held, moved to item 24 (owner, 2026-12-23).

## Proposed outcome

- **Ringing for a group call.** An incoming group voice or video call rings as a 1:1 call does (the call
  notification, the lock-screen IncomingCall screen, Answer and Decline), with the group's name and photo and who is
  calling: "Maya is calling · Family". The spec checks what declining here tells the others.
- **Joining.** Answering puts the owner in the call; the call screen shows the group, who has joined and who is still
  being rung, with an "Experimental" label. People joining and leaving show as they happen. Mute, the route picker,
  the earpiece at the ear, hold for a mobile call and leaving the screen work as in a 1:1 call (item 25).
- **Video in a group call.** Each person whose camera is on shows in a tile; the owner turns their own camera on and
  off as in item 26.
- **Starting a group call** (question 3). Voice and Video buttons in a group's top bar and in Group info; a
  confirmation says how many people it rings. If WhatsApp refuses group calls from linked devices for this account,
  ZapFast says so in plain words and suggests answering when someone else calls.
- **Call links.** A `call.whatsapp.com` link in a chat or from another app opens a "Join call?" sheet and joins the
  call when confirmed.
- **The Calls tab.** Group rows can call the group back, with the same confirmation; missed group calls notify as
  missed 1:1 calls do.
- **Turned off.** A switch turns group calls off; ZapFast then behaves as item 25 left it (the "answer on your phone"
  notice, no group buttons).
- **The tile.** A ZapFast tile in Quick Settings shows the connection's state in the connection notification's words
  ("Connected", "Connecting…", "Waiting for network", "Not linked", "Logged out", "Can't connect"), lit when
  connected, and opens ZapFast when tapped.

The owner would notice it the first time the family group calls and the second phone rings and joins, and the first
time they pull down Quick Settings and see "ZapFast · Connected".

## Affected users and systems

- **Users:** the owner, on the OnePlus Nord CE 4 and the Moto, and everyone in the groups they call or are called
  from, and anyone on a call link they join.
- **Modules:** [06 Calls](../../system-review/06-calls.md) (the group call state, ringing, the group call screens and
  tiles, call links, group rows on the Calls tab, the switch), [08 Notifications and system
  integration](../../system-review/08-notifications-and-system.md) (group call notifications, call-link handling from
  other apps, the Quick Settings tile), [03 Conversation and
  messaging](../../system-review/03-conversation-and-messaging.md) (call buttons in a group's top bar, call links in
  messages), [05 Chat info, groups and contacts](../../system-review/05-chat-info-groups-and-contacts.md) (Voice and
  Video in Group info), [09 Settings, privacy and security](../../system-review/09-settings-privacy-and-security.md)
  (the group calls switch and the tile row on item 28's screens), [10 Platform](../../system-review/10-platform.md)
  (the bridge's roster, caller, link and per-person video, the fork change).
- **Outside systems:** WhatsApp's servers and call service, the owner's primary phone and other linked devices (they
  ring too), every member of a group that is called (they are all rung), people on a call link (often not the owner's
  contacts), Android Telecom, the Quick Settings panel.

## Constraints

- **Documents now, build later** (owner, 2026-12-22): only the intent, spec and plan are written now. Plan part 1 (the
  fork change, bridge, data, call service and the tile's service, no screens) follows the spec; part 2 (the screens)
  follows once items 25 and 26 have their screens planned (their plan part 2), because the group call screens extend
  theirs. It is built in the owner's own Claude Code session, after item 30 in the build order.
- **Work it meets** (checked 2026-12-24 on `main` and the open pull requests):
  - **Item 25** (TR-068, change 040, spec accepted, plan part 1 in PR 112) owns the call service, the call state,
    Telecom, call audio and its seam, the call screens, the Calls tab and the phone-only path. Its fork change turns
    group calls off in the core's Android build and sends group offers down the phone-only path; this item turns that
    back on. Its rules for calls from locked chats (ring as "Locked chat") and which app rings apply to group calls
    unchanged.
  - **Item 26** (TR-076, change 042, intent drafted in PR 108) owns the camera seam, the video renderer, the corner
    preview and picture-in-picture, and leaves group video and its tiles to this item. Its answers decide what a group
    video tile can reuse.
  - **Item 22** (TR-065, change 037, spec in PR 99) leaves Voice and Video in Group info and in a group's top bar to
    this item.
  - **Item 15** (TR-057, change 030, plan part 1 agreed) handles `wa.me`, `whatsapp://` and invite links and leaves
    `call.whatsapp.com` here; this item adds call links the same way.
  - **Item 28** (TR-072, change 044, intent in PR 110) holds Settings › Notifications with the Incoming calls and
    Missed calls rows, and the Linked device screen; this item adds a row to each (questions 2 and 10).
  - **Item 23** (TR-066, change 038): a call from a locked group rings as "Locked chat", as item 25 agreed.
  - **Item 30** (TR-074, change 046, intent in PR 106) comes before this item and does not wait for it.
- **One fork change, bundled** (TR-036): group calls on in the core's Android build, set by the app (question 1). It
  touches the call and worker call files that items 25 and 26's fork changes also touch, so it is rebased on theirs
  and goes in after them. The roster, caller, link flag and per-person video are bridge changes, not fork changes; the
  spec confirms each against the core.
- **The real account and other people.** A group call rings every member of the group and their devices; a call link
  can put the owner with strangers. Hands-on runs call only the group and the call link the owner names for that run
  (CLAUDE.md "Safety"; question 11). CI and screenshot tests use `FakeCoreBridge` and DESIGN §12 sample data only.
- **No new permissions** beyond items 25 and 26's (microphone, camera, Telecom, the phone-call foreground service,
  full-screen notifications). The tile needs none; Android shows it only after the owner adds it.
- **No design for the group screens.** DESIGN has VoiceCall, VideoCall and IncomingCall for 1:1 calls only, plus an
  add-person button and Group info's call buttons; nothing for a roster or a grid of tiles, and nothing for the tile
  (Android draws it). Question 5.
- **What must not change:** 1:1 calls as items 25 and 26 build them; the connection service and its notification
  (change 006); the call rows in conversations and the Calls tab's existing rows; the layering rules (TRD §6.2).
- Names, numbers, call links and call audio or video never go into logs, fixtures, screenshots or commits (PRD
  F-SEC-8); nothing from a call is recorded or stored.

## Open questions

For the owner, in one message. Each has a recommendation.

1. **The fork change.** Item 25's fork change makes group calls off in the core's Android build. Turn them on with a
   switch the app sets when the core starts, so ZapFast's own setting (question 2) can turn them off without a
   rebuild? Recommendation: yes, as this item's one fork change, after items 25 and 26's.
   **Answer (owner, 2026-12-24):** yes.

2. **"Experimental" and a way to turn group calls off.** Mark group calls "Experimental" on the group call screen and
   the ringing screen, and add a switch **"Group calls (experimental)"** under item 28's Settings › Notifications,
   beside Incoming calls, on by default? Off, ZapFast behaves as item 25 left it: the "answer on your phone" notice and
   no group call buttons. Recommendation: yes, on by default.
   **Answer (owner, 2026-12-24):** yes.

3. **Starting group calls, not only joining.** The PRD says "join and receive". The core can also start one, which
   rings every member. Add Voice and Video to a group's top bar and Group info (item 22 left the place), each asking
   first "Call Family? This rings its 6 members.", and when WhatsApp refuses group calls from linked devices for this
   account, say "WhatsApp hasn't turned on group calls from linked devices for your account yet. Ask someone in the
   group to call, and answer here."? Recommendation: yes, with the confirmation every time.
   **Answer (owner, 2026-12-24):** yes.

4. **Calling a group back.** From a group row on the Calls tab and from a missed group call notification, call the
   group back with the same confirmation as question 3? Recommendation: yes; a missed group call notification has Call
   back and Message as a 1:1 one does.
   **Answer (owner, 2026-12-24):** yes.

5. **The group call screens.** DESIGN draws no group call. Design them in ZapFast's own Material 3 Expressive style,
   built from VoiceCall and VideoCall (as the map card was for item 20): for voice, the group's photo in the hero shape
   with a row of people under it, the joined ones in colour and the ones still ringing dimmed, and the count "4 in
   call"; for video, a grid of tiles in rounded shapes, one per person, the camera-off ones showing their avatar? The
   spec describes them and you approve the screenshots. Recommendation: yes.
   **Answer (owner, 2026-12-24):** yes.

6. **Video in group calls.** Include video, joining every group call with the camera off (you turn it on), even for a
   group video call? The desktop's note says group video froze every few seconds, so the screen offers voice-only
   tiles when the picture stalls. Recommendation: yes, camera off at the start.
   **Answer (owner, 2026-12-24):** yes.

7. **Adding someone to a running call.** DESIGN's VoiceCall has an add-person button, but the core has no command to
   add a person to a call. Leave the button out? Recommendation: yes, leave it out.
   **Answer (owner, 2026-12-24):** yes.

8. **Call links.** Open `call.whatsapp.com` links tapped in a chat or chosen from another app (ZapFast in the link
   chooser, as item 15 does for `wa.me`), with a sheet "Join voice call?" that says people you don't know may be on it,
   then Join or Cancel? Making call links is not offered (the core cannot). Recommendation: yes.
   **Answer (owner, 2026-12-24):** yes.

9. **The tile.** Label **ZapFast**, the state as its second line in the connection notification's words, lit only when
   connected; a tap opens ZapFast (asking to unlock the phone first when it is locked); a long press opens Settings ›
   Linked device (item 28); no switch that starts or stops the connection. Recommendation: yes.
   **Answer (owner, 2026-12-24):** yes.

10. **Adding the tile.** Android 13 and later can show its own "Add tile" prompt. Offer it only from a row **"Add to
    Quick Settings"** on item 28's Linked device screen, never unasked? Recommendation: yes.
    **Answer (owner, 2026-12-24):** yes.

11. **Hands-on runs.** Group calls ring several real people. Which may a run use? Recommendation: one group the owner
    names for the run, every member told beforehand; a call link only one the owner makes for the run on the primary
    phone; starting a call only in that group; no other group or link. The tile needs nobody else.
    **Answer (owner, 2026-12-24):** yes.

## Revisions

- 2026-12-24: drafted.
- 2026-12-24: the owner's answers recorded under each question (yes to every recommendation, the fork change
  included; "Proceed with your recommended options for all of them").
- 2026-12-24: accepted by the owner.
- 2026-12-24: item 26's triage ID corrected to TR-076 (it was renumbered after this intent was written).
