# Spec: group calls and the Quick Settings tile

**Status:** Accepted (owner, 2026-12-24)
**EGM review:** spec 2026-12-24: 0 blocker, 27 major, 42 nit; 55 fixed, 0 contested, 8 escalated, 6 declined
**Triage:** [TR-075](../../triage.md) · **Intent:** [intent.md](intent.md) · **Written:** 2026-12-24
**From:** [PRD §9.13](../../../PRD.md#913-calls-cal) F-CAL-9; [PRD §9.18](../../../PRD.md#918-android-system-integration-sys)
F-SYS-6; [PRD §11.6](../../../PRD.md#116-calls); [TRD §7.10](../../../TRD.md#710-calls-f-cal-), T-13, T-14;
[DESIGN](../../design/DESIGN.md) §11 "VoiceCall", "VideoCall", "IncomingCall", "GroupInfo", "Calls";
[spec 040](../040-voice-calls/spec.md) (voice calls, accepted); [intent 042](../042-video-calls/intent.md) (video
calls, accepted); [spec 006](../006-connection-service/spec.md) (the connection notification) ·
[build order](../../README.md#build-order) item 31
**Modules:** [06 Calls](../../system-review/06-calls.md),
[08 Notifications and system integration](../../system-review/08-notifications-and-system.md),
[03 Conversation and messaging](../../system-review/03-conversation-and-messaging.md),
[05 Chat info, groups and contacts](../../system-review/05-chat-info-groups-and-contacts.md),
[09 Settings, privacy and security](../../system-review/09-settings-privacy-and-security.md),
[10 Platform](../../system-review/10-platform.md)

<!-- Status becomes: Accepted (owner, YYYY-MM-DD) | Superseded by change NNN.
     EGM review becomes the result line written by the egm-gate skill, or: skipped (role, YYYY-MM-DD): reason.
     It must be one of those two before the status is Accepted.
     Behaviour as a user or caller sees it. How to build it belongs in plan.md. -->

## Summary

Once items 25 and 26 are built, ZapFast handles 1:1 voice and video calls but leaves every group call to the primary
phone. This spec lets ZapFast ring for, answer, start and leave group voice and video calls, marked "Experimental"
and always joined with the owner's camera off, join `call.whatsapp.com` links, and turn it all off with one switch.
It also adds a ZapFast Quick Settings tile that shows the connection's state and opens ZapFast.

## Words used here

- **From [spec 040](../040-voice-calls/spec.md#words-used-here):** the owner, the core, the fork, the bridge, the fake
  core, the primary phone, this device, connected, running, a person's name (the F-CON-1 rule) and their first name,
  a call, the live call, the call's phase, the outcome, the call log, the Calls list, an Android call, a mobile call,
  the route, the call screen, the ringing screen, the ringing notification, the ongoing call notification, the
  phone-only notice, rings on the phone only, a privacy id, a locked chat, the two phones. Also from spec 040's
  sections: which app rings and a second call ("Ringing"), the ear rule, the bottom bar, the status bar chip, the
  return bar and hold ("The call screen"), the badge ("The Calls tab").
- **From [intent 042](../042-video-calls/intent.md) (item 26):** the camera seam (the way ZapFast hands its own camera's
  pictures to the core), the camera button, the corner preview, picture-in-picture, the thermal steps.
- **The `desktop` and `core` builds:** the fork builds the core in two ways, by a Rust feature. `desktop` is the fork's
  own computer app; `core` is the core alone, as ZapFast uses it. Spec 040 describes both.
- **WhatsApp's call server** is WhatsApp's side of a call. **ZapFast's call service** is item 25's Android service that
  holds a live call on this device.
- **A group call:** a WhatsApp call in a group chat, or one joined through a call link. **A several-person call** is
  one started with several people outside any group: WhatsApp gives it a roster but no group (the core rings it in its
  creator's 1:1 chat, `src/backend/worker/calls.rs` `offer_chat`). Everything said here of a group call holds for it,
  except where it says otherwise. **A 1:1 call** is any other call.
- **A group's members** are the people in the group other than the owner. "A group of 6" means 6 members.
- **The roster:** the core's list of the other people on a group call: who rang (the caller), and for each person
  whether WhatsApp counts them as joined or only rung, and whether their camera picture is arriving. The owner is not
  on it.
- **Joined** people are in the call; **rung** people are being asked and have not joined. A person who leaves drops
  off the roster.
- **A call link:** a `call.whatsapp.com/voice/…`, `/audio/…` or `/video/…` address. `/voice/` and `/audio/` are
  voice calls; `/video/` is a video call. The part after the last `/` is the link's **token**. A link belongs to no
  chat.
- **The group switch:** "Group calls (experimental)" in Settings › Notifications (intent question 2). **On** is the
  default.
- **The group call screen:** this spec's call screen for a group call, voice or video (below). **A grid tile** is one
  person's box in the video grid; **the Quick Settings tile** is always called that in full.
- **The 427 refusal:** WhatsApp's refusal, code 427, when it has not turned on group calls from linked devices for this
  account. The core infers it from the account's `enable_web_group_calling` flag being off or from "error 427" in the
  refusal (`src/calls.rs` `GroupRefusal::of`), and reports it with its own text (`GROUP_CALLS_NOT_ENABLED`).
- **Item N, change N:** the build order's lines and their folders, as spec 040 uses them. Item 26 is TR-076, change
  042; item 28 is TR-072, change 044; item 29 is the motion and haptics item. **Step 3a** is the UI overhaul's
  conversation step, which owns the conversation's top bar.
- **Spec question N** is a question in this spec's "Questions for the owner"; **intent question N** is one in
  [the intent](intent.md#open-questions).

## Decisions taken from the intent

- One fork change: group calls are turned on or off at run time by the app, in place of item 25's build-time off;
  it goes in after items 25 and 26's fork changes (intent question 1). It is the switch alone (spec question 8).
- "Experimental" on the group call screen and the ringing screen; the group switch beside Incoming calls, on by
  default; off, ZapFast behaves as item 25 left it (intent question 2).
- Voice and Video in a group's top bar and Group info, each asking first, with the 427 refusal in plain words (intent
  question 3).
- Calling a group back from the Calls tab and the missed group call notification, with the same question (intent
  question 4).
- ZapFast's own group call screens in Material 3 Expressive, approved by screenshot (intent question 5).
- Video included; every group call joins with the owner's camera off; stalled pictures fall back to the person's
  avatar, with a way to hide all pictures (intent question 6).
- No add-person button (intent question 7).
- Call links open a "Join call?" sheet; no link is made here (intent question 8).
- The Quick Settings tile: "ZapFast", the state as its second line, lit only when connected, tap opens ZapFast, long
  press opens Linked device, no connection switch (intent question 9).
- The Quick Settings tile is offered only from a row on Linked device (intent question 10).
- Hands-on runs use one group the owner names, its members told, and only a call link the owner makes for the run
  (intent question 11).

## Slices

Plan part 1 is the fork change, the bridge, the data and the services; part 2 is the screens, once items 25 and 26
have planned theirs. Each slice works without the next, within the needs it names.

- **Slice A, ringing and joining, voice:** the fork change, the group switch, group voice calls ringing here,
  answering, declining, answered or declined elsewhere, the group voice call screen, leaving, missed group calls,
  locked groups. Needs item 25's fork change and this item's.
- **Slice B, starting a group voice call:** Voice in the group's top bar and Group info, the confirmation, the 427
  refusal, group rows on the Calls tab calling back by voice.
- **Slice C, group video:** ringing for, answering and starting group video calls, the grid, the owner's camera,
  stalls, picture-in-picture, video call links. Needs item 26's camera seam, running a video call with the camera off
  from its first frame (the core refuses any video call without its video pipeline, `src/calls.rs` `require_video`).
- **Slice D, call links:** voice links in messages and from other apps, the sheet, joining.
- **Slice E, the Quick Settings tile:** the tile service and the Linked device row. Runs on today's core, needs item
  28's Linked device screen for its row and long press, and can ship before slices A to D.
- **Before slice C ships:** a group video call rings on the phone only with "Group video call · answer on your phone";
  no Video button is shown; a group row's button calls back by voice only for a voice call and is absent for a video
  one; a video call link shows the snackbar **"Open this video call link on your phone"**.

## What will change

### The group switch (slice A; intent question 2)

- **Where:** Settings › Notifications (item 28), beside Incoming calls: **"Group calls (experimental)"**, with the
  second line **"Ring, answer and join group calls here. Video may freeze."** On by default.
- **On:** everything below.
- **Off:** as item 25 left it. A group call rings on the phone only with the phone-only notice ("Group voice call ·
  answer on your phone", "Group video call · answer on your phone"); no call buttons in groups or Group info; group
  rows on the Calls tab have no call button; a call link shows the snackbar **"Group calls are off in ZapFast"** with
  **Settings**, which opens the switch.
- **Changing it** applies from the next call (spec question 9). A call that is up or ringing here when it changes
  goes on as it was; nothing is sent to WhatsApp.
- **Stored** in ZapFast's settings, not on WhatsApp; it survives restart and is reset to on by unlinking.

### Ringing for a group call (slice A; video in slice C)

- **As a 1:1 call rings** (spec 040, "Ringing"): the Incoming calls channel, the ringing notification, the ringing
  screen over the lock screen, Answer and Decline, the 2-minute limit. Item 25's rules for which app rings and for
  a second call while one is up apply unchanged (a second call rings on the phone only).
- **Who:** the title is the group's name; the picture is the group's photo. The line under the title says who rang:
  **"Maya is calling"**, by the F-CON-1 rule; with no caller on the roster, **"Group call"**. The state line is
  **"Group voice call"** or **"Group video call"**. Under it, the **"Experimental"** label (below).
- **A several-person call:** the title is **"Maya and 3 others"** (the caller, then the count of the other people on
  the roster) and the picture is the caller's avatar.
- **Who else, on the ringing screen only:** under the state line, up to three avatars of joined people and
  **"3 in call"**, counting the joined people on the roster (the owner is not counted while ringing), or nothing while
  none has joined. It follows the roster while it rings. The ringing notification has no avatar row.
- **No quick replies** (spec question 1): a group's ringing screen and notification have Answer and Decline only.

### A locked group (item 23; slices A to C)

A call from a locked group shows **"Locked chat"** and the `lock` icon in place of the group's name and photo, with no
caller's name and no one's name or avatar, on every call surface, as item 25 does for 1:1 calls:

- the ringing screen and the ringing notification;
- the call screen: the name line, the people row (it shows the count only, "4 in call"), the "In this call" sheet (it
  lists "You" and the count, no one else) and the grid tiles (pictures with no names);
- the ongoing call notification ("Locked chat · 4 in call"), the status bar chip, the return bar and
  picture-in-picture (the `lock` icon, never a picture);
- the missed group call notification ("Missed call · Locked chat", no actions; a tap opens item 23's Locked chats
  folder after authentication; not counted in the badge); on the Calls tab its rows are left out, as item 25 does.

### Answering and declining (slice A; video in slice C)

- **Answer** joins the call with the microphone on and the camera off, a voice or video call alike (intent question
  6). It needs the microphone as item 25 asks for it; a video call also needs item 26's camera seam, not the camera
  permission, since no picture is sent until the owner turns the camera on.
- **Decline** sends WhatsApp's decline. In a group call one member's decline speaks for that member alone and the
  call goes on for the others (`src/calls.rs` `Call::signaling`, about line 2826). This device stops ringing; whether
  the owner's other devices and the primary phone stop too is checked in the plan (see Risks). It is logged as
  declined.
- **Answered or declined on the primary phone or another device:** ringing stops here, as for a 1:1 call.
- **The caller gives up, or nobody answers for 2 minutes:** a missed group call (below).

### The group call screen, voice (slice A; intent question 5)

DESIGN has no group call screen. This one follows VoiceCall's layout in Material 3 Expressive; the owner approves its
screenshots (AC-20).

- **Top:** the group's name, then the state line, then the **Experimental** label: a small tonal chip with the
  `science` icon and the word "Experimental".
- **Hero:** the group's photo in the hero shape of VoiceCall, breathing with the loudness of the sound arriving, as
  item 25's hero does. With no group photo, the group's initials in the hero shape. A several-person call shows the
  caller's avatar and the title "Maya and 3 others".
- **People row:** under the hero, a row of avatars with first names below, joined people first in the roster's order,
  then rung people. Joined ones are in full colour; rung ones are dimmed to 38 % with **"Ringing"** under the name. It
  scrolls sideways when it does not fit. A person joining or leaving animates in or out (item 29's motion rules;
  none with reduced motion).
- **Count:** the state line reads, by phase: **"Calling…"** (a call the owner started, until WhatsApp's call server
  accepts it), **"Ringing 6 people…"** (after it accepts, before anyone joins), **"Connecting…"**, then
  **"4 in call · 12:04"** (joined people plus the owner, then the call's length), **"On hold"** as item 25 says.
- **In this call:** tapping the people row opens a sheet titled **"In this call"**: the owner first as **"You"**, then
  joined people, then **"Ringing"** people, each by the F-CON-1 rule. A row does nothing when tapped; the sheet closes
  by swipe or Back, and the call screen stays.
- **Controls:** item 25's bottom bar: mute, the route chip and its sheet, and **Leave** in place of End, with the
  `call_end` icon and the error colour. No camera button in a group voice call (spec question 7): it stays voice. No
  add-person button (intent question 7), no more button.
- **The rest from item 25:** the screen staying on, the ear rule, minimize, the ongoing call notification ("Family ·
  4 in call"), the status bar chip, the return bar, hold for a mobile call, the "Answered on another device" words.

### Leaving and the end (slice A)

- **Leave** takes the owner out; the call goes on for the others. The screen shows **"You left"** for 2 seconds and
  closes. The call is logged with its length.
- **When the last other person leaves,** WhatsApp's call server ends the call with its "group_call_ended" reason,
  which the core reads (`src/calls.rs`, about line 3702): **"Call ended"** for 2 seconds, as item 25.
- **A call the owner started that nobody joins:** ZapFast ends it after 2 minutes with **"No answer"**, by hanging up,
  which the core records as no answer for an outgoing call that never connected. The core's own 2-minute limit covers
  only calls ringing here (`src/calls.rs` `ring_lapsed`).
- **The connection drops:** as item 25, "Connection lost".

### Starting a group call (slice B; video in slice C; intent question 3)

- **Where:** **Voice** (`call`) and **Video** (`videocam`) buttons in a group's top bar (step 3a's top bar, where item
  25 put the 1:1 call button and item 26 the video button) and Voice and Video in Group info (item 22's place for
  them).
- **Not shown:** with the group switch off, in a group the owner has left, in an announcement group where the owner
  cannot send, in a community's announcements group, and in a group with no members.
- **Not connected:** the buttons show, and a tap gives item 25's "Connect to WhatsApp to make a call".
- **The question, every time:** a dialog **"Call Family?"** with **"This rings its 6 members."** (**"This rings 1
  member."** for one) and **Call** and **Cancel**. For a video call the title is **"Video call Family?"** and the text
  adds **"Your camera starts off."**. Nothing is sent before Call. No warning is shown before it about the 427 refusal
  (spec question 13).
- **Large groups** (spec question 2): in a group of more than 32 people, the owner included, the dialog says **"Group
  calls can ring up to 32 people. Start this one on your phone, where you can pick who to ring."** with **OK** only.
  (The plan confirms WhatsApp's current limit and uses it.)
- **After Call:** the group call screen opens with "Calling…", then "Ringing 6 people…".
- **The 427 refusal:** the screen closes and a snackbar says **"WhatsApp hasn't turned on group calls from linked
  devices for your account yet. Ask someone in the group to call, and answer here."** The core's own text for it,
  which says "from a computer", is not shown.
- **Any other refusal:** item 25's snackbar for a call that could not be placed; the core's error text is not shown.
- **A call already up:** item 25's "You're already on a call".

### The Calls tab and missed group calls (slices A and B; intent question 4)

- **Group rows** (item 25 lists them already): the group's name and photo, with the `group` icon after the outcome
  icon. Their button calls the group back the way the call was made (voice or video, item 26's rule), through the
  same question as "Starting a group call". A tap on the row opens the group's chat (item 25).
- **Several-person rows:** "Maya and 3 others" with the `group` icon and no call button, since nothing here can ring
  the same people again; a tap opens Maya's chat.
- **Call link rows** (slice D): **"Call link"** with the `link` icon and no call button; a tap does nothing. The core
  has no command to rejoin a link from the log (its commands are listed in `src/backend.rs`).
- **A missed group call notification** (item 25's Missed calls channel): title the group's name; text **"Missed
  group voice call from Maya"** or **"Missed group video call from Maya"**, or **"Missed group voice call"** or
  **"Missed group video call"** with no caller. **Call back** opens ZapFast to the question dialog (a notification
  button cannot ask); **Message** opens the group's chat. One notification per group with the count, as item 25 does
  per chat.
- **The badge** counts missed group calls as missed calls (item 25).

### Group video (slice C; intent question 6)

- **The owner's camera starts off** in every group call: one answered, one the owner started and one joined through a
  video call link. No picture of the owner leaves the phone until they tap the camera button. The camera permission
  is asked then (item 26's rule).
- **The grid:** when at least one other person's picture is arriving, the screen shows a grid of tiles in place of the
  hero, one per joined person, the owner not included:
  - 1 person: one grid tile filling the screen; 2: two stacked (side by side in landscape); 3 or 4: 2 by 2; 5 or 6:
    2 by 3; 7 or more: 2 columns that scroll, 6 visible at a time. Sizes and spacing come from the screenshots the
    owner approves (AC-20).
  - Each grid tile has the person's first name at the bottom on a scrim.
  - A person whose camera is off shows their avatar in the grid tile on the surface colour.
  - **More than 16 cameras on:** the core decodes at most 16 people's pictures (`src/calls.rs` `MAX_REMOTE_STREAMS`);
    the others show their avatar, and that does not count as a stall.
- **The owner's picture** is item 26's corner preview while their camera is on, draggable as item 26 says; tapping it
  does not swap (a group has no single big picture).
- **A stalled picture** (intent question 6): a grid tile whose picture has not changed for 2 seconds while the
  person's video is on shows their avatar with **"Picture paused"** until frames come again. When 3 or more people's
  pictures have each stalled within the last minute, a chip above the controls offers **"Video is choppy · Voice
  only"**. Tapping **Voice only** hides every arriving picture for the rest of the call (grid tiles show avatars); the
  owner's camera stays as they set it (spec question 10). **Show video** on the same chip shows the pictures again.
  The plan sets the 2-second and 3-person values and the owner confirms them with the screenshots.
- **Picture-in-picture** (item 26's rule for leaving the screen): it shows the picture of the one person whose camera
  is on when exactly one is; otherwise the group's photo with "4 in call". Mute and Leave buttons. With no picture
  arriving, the voice call's return bar is used instead, as item 26 does for a voice call.
- **The thermal steps and quality caps** are item 26's and apply to the owner's camera unchanged. Heat and battery
  with many pictures arriving are measured in the hands-on runs (spec question 12).
- **Speaker first:** a group video call starts on the speaker (item 26's route rule); a group voice call on the
  earpiece (item 25).

### Call links (slice D; video links in slice C; intent question 8)

- **Where they open:** a `call.whatsapp.com` link tapped in a message (item 15's link handling sends it here), and one
  chosen from another app: ZapFast joins Android's link chooser for `https://call.whatsapp.com/…` as item 15 does for
  `wa.me`. ZapFast does not claim the domain as its own, so Android shows the chooser.
- **The sheet:** **"Join voice call?"** (for `/voice/` and `/audio/`) or **"Join video call?"** (for `/video/`), the
  text **"People you don't know may be on this call. Your camera starts off."** (the second sentence for video only),
  **Join** and **Cancel**. Nothing is sent before Join.
- **Join** opens the group call screen with **"Joining…"** and Leave, which cancels the join. It stays so until the
  owner is in or the join fails (spec question 6). Once in, the people row and the count show as for any group call;
  the name line reads **"Call link"** and the hero shows the `link` icon.
- **A link that cannot be joined** (expired, refused, the call ended): the screen closes with a snackbar **"Couldn't
  join this call. The link may have expired."**; the core's error text is not shown.
- **A malformed link** is treated as an ordinary web link (item 15).
- **A call already up:** "You're already on a call", and the sheet does not open.
- **With the group switch off:** "Group calls are off in ZapFast" with Settings (above).
- **Making a call link** is not offered: the core has no command for it (`src/backend.rs`).

### The Quick Settings tile (slice E; intent questions 9 and 10)

- **What it shows:** label **ZapFast**; the `bolt` icon (the connection notification's); a second line, by these rules
  in order:
  1. ZapFast is not linked: **"Not linked"**.
  2. ZapFast's connection service is not running (the owner stopped it, or Android did): **"Off"** (spec question 3).
  3. Otherwise the connection notification's title by spec 006's table, first row that applies: **"Can't connect.
     Tap to open"**, **"Logged out"**, **"Connected"**, **"Waiting for network"**, **"Connecting…"**.

  The strings are the same resources the notification and the chat list use.
- **Binding starts nothing:** when Android shows the Quick Settings tile, ZapFast reads whether it is linked and
  whether its connection service is running without starting the service or the core.
- **Lit** (Android's active state) only when "Connected"; otherwise inactive, never unavailable, so a tap always works.
- **Live:** while the Quick Settings panel is open, the Quick Settings tile follows changes of state.
- **Tap:** opens ZapFast's main screen and closes the panel. With the phone locked, Android asks for the unlock first.
  App lock (item 23) then asks as usual. The tap starts nothing itself: opening ZapFast starts the connection as an
  open always does.
- **Long press:** opens Settings › Linked device (item 28), behind app lock.
- **No switch:** the Quick Settings tile never starts, stops or reconnects the connection.
- **Privacy:** the Quick Settings tile shows only the state, never a name, number, message or count, so it shows
  nothing private on the lock screen.
- **Adding it** (intent question 10): Linked device gets a row **"Add to Quick Settings"** with the text **"See
  ZapFast's connection from Quick Settings."**
  - On Android 13 and later, the row shows Android's own "Add tile" prompt; when the Quick Settings tile is already
    there, Android says so.
  - On Android 12, the row opens a sheet with the steps: **"Swipe down twice, tap the pencil, then drag ZapFast into
    your tiles."** with OK.
  - ZapFast never shows the prompt unasked.

### Permissions (all slices)

- None new. The Quick Settings tile needs no permission. Group calls use items 25 and 26's microphone, camera,
  Telecom, foreground service and full-screen notification rules unchanged.

### Accessibility (all slices)

- The ringing screen and the call screen read the group's name, then "Experimental", then the state line and the
  count. The people row is one TalkBack element: "4 in call: Maya, Sam, Ade. Ringing: Lin. Double-tap to see
  everyone."; each grid tile reads "Maya, camera on" or "Maya, camera off", and "picture paused" when stalled.
- People joining and leaving are polite announcements (they wait for TalkBack to finish speaking), at most one every
  5 seconds ("Sam joined", "Sam left", "2 people joined").
- The question dialog, the call link sheet and the "Add to Quick Settings" row follow DESIGN §6's dialog and list
  rules. Haptics as item 25 (`CONFIRM` on Call and Join).
- The Quick Settings tile's label and second line are its content description; Android reads its state.

### Bridge (module 10; all slices)

What a caller sees; the plan says how.

- **Commands:** turn group calls on or off in the core (sent at every core start, before it connects, and when the
  group switch changes); start a call in a group chat, voice or video; join a call link by its token, voice or video,
  and cancel it while joining; turn the owner's camera on and off (item 26's); the rest as item 25.
- **Events:** the live call gains its roster (the caller, and each person's chat id, joined and video flags), whether
  it came from a call link and whether it is a several-person call; the 427 refusal as its own event, mapped from the
  core's existing refusal (`GROUP_CALLS_NOT_ENABLED`), apart from other refusals; each remote video frame tagged with
  whose it is (none for a 1:1 call).
- **The call log** entries keep item 25's group flag and add whether the call was through a link.
- **The core's refusal and error texts** are mapped to this spec's words and never shown as they are.
- **The fake core** does each of these: rosters that grow and shrink, rung people joining, the caller missing, a
  several-person call, the 427 refusal, a link joined and a link refused, per-person frames and stalls, more than 16
  cameras on, and the switch in both positions.

### The fork change (module 10; intent question 1; spec question 8)

One fork pull request, rebased on items 25 and 26's and going in after them. What it does, not how:

- **A run-time switch for group calls,** and nothing else: in place of item 25's build-time off, the core reads a
  switch the app sets through a new command. Its default is off in the `core` build and on in the `desktop` build, so
  the fork's computer app behaves as before and the core is off until the app says otherwise. Every place that reads
  it today (starting a call, a call ringing, joining a link) reads it the same way. The fork's tests keep their way of
  setting it per test.

### Where each behaviour comes from

| Behaviour | Source |
|---|---|
| Roster, caller, joined and video flags | The core today (`src/calls.rs` `GroupCall`, `Participant`) |
| Call link flag, joining and cancelling a join | The core today (`src/calls.rs` `join_link`) |
| Per-person pictures, at most 16 | The core today (`src/calls.rs` `MAX_REMOTE_STREAMS`) |
| A member's decline leaves the call running | The core today (`src/calls.rs` `Call::signaling`, about line 2826) |
| The call ending when the last person leaves | WhatsApp's call server; the core reads "group_call_ended" |
| The 427 refusal and its text | The core today (`GroupRefusal::of`, `GROUP_CALLS_NOT_ENABLED`); the bridge maps it |
| Turning group calls on and off at run time | This item's fork change |
| A video call with the camera off from its first frame | Item 26's camera seam |
| "No answer" for a started call after 2 minutes | ZapFast (a timer that hangs up) |
| The group switch, stalls, Voice only, the grid | ZapFast |
| The Quick Settings tile's state | ZapFast, from the connection service (change 006) |
| What the primary phone does on a decline, Leave and Call back | WhatsApp's call server; checked in the plan |

## What will not change

- **1:1 calls** as items 25 and 26 build them, including the phone-only rules for a second call and for a call ZapFast
  does not ring.
- **The connection service** (change 006) and its notification. The Quick Settings tile only reads the same state.
- **The call rows in conversations** and the chat list's call lines.
- **Adding someone to a running call,** making call links, picking who to ring in a large group: not offered.
- **Screen sharing, reactions in a call, raising a hand:** not offered; the core has no command for any of them
  (`src/backend.rs`).
- **Group Info's other actions** (item 22): unchanged; Voice and Video are added beside them.
- **No call audio or video is recorded or stored;** no picture of a real call goes into a screenshot or a test.

## Rules and edge cases

- **Two taps** on Call in the dialog, on Join or on Answer: one action.
- **The group's members change during the dialog:** the count is the group's members when the dialog opened;
  WhatsApp rings the current members.
- **A group call arrives while the question dialog is open:** the ringing screen takes over and the dialog closes.
- **A person on the roster with only a privacy id:** "Unknown" (F-CON-1); someone not saved: "~Ada" or their number.
- **More than 32 on the roster** (a call link): the people row and the grid show everyone; the grid scrolls.
- **The owner is removed from the group during the call:** the call goes on (assumed to be WhatsApp's rule; checked
  in the plan); the group's buttons go away after it.
- **The core is not running** when a group call arrives: nothing rings here, as item 25.
- **The group switch is off and a call link is tapped in a chat:** the snackbar, nothing sent.
- **Rotation and folding:** the group call screen, the grid and the sheet keep their state.
- **The Quick Settings tile with ZapFast uninstalled or its data cleared:** Android removes it; nothing to do.
- **The Quick Settings tile during a call:** it shows the connection's state only; calls do not change it.
- **Logs:** each action logs its kind, phase, outcome and the roster's counts only: no id, name, number, call link
  token or picture (PRD F-SEC-8). Call link tokens are masked by the bridge's scrubber as call ids are (item 25).

## Alternatives considered

- **Join only, never start** (the PRD's "join and receive"): not taken ([intent question 3](intent.md#open-questions));
  starting is one dialog away, and nothing is sent without a second tap.
- **The camera on at the start, as item 26 does for 1:1 video:** not taken (intent question 6); a group may hold
  people the owner does not expect, and on the fork's computer app group video froze every few seconds.
- **Keeping group calls off in the build and turning them on with a rebuild:** not taken (intent question 1); the
  switch lets the owner turn them off when they misbehave.
- **The Quick Settings tile starting and stopping the connection:** not taken (intent question 9); a stopped
  connection is how messages are missed.
- **Quick replies on a group ring:** not taken (spec question 1); a decline message would go to the whole group.
- **Handing a call link to the primary phone instead of joining here:** not taken (intent question 8); the owner
  wants to join here, and the phone remains the way when the group switch is off.
- **A big picture for the loudest person** (WhatsApp's speaker view): not possible here; the core reports no per-person
  loudness (`Participant` has only `id`, `joined` and `video`). A grid is used.
- **A command that tells the core which pictures to decode:** not taken (spec question 12); it widens the fork, and
  the cost is measured first.

## Risks and limits

- **A group call reaches every member** and their devices; a call link reaches strangers. The confirmation and the
  sheet guard every start; hands-on runs follow AC-24.
- **WhatsApp may refuse group calls from linked devices** (the 427 refusal) for this account; then only answering
  works. The 427 snackbar says so; accepted in intent question 3.
- **Group video freezes** on the fork's computer app, whose group video has no forward error correction. Limited by
  camera off at the start, the stall fallback and the Voice only chip; accepted as "Experimental".
- **Decoding many pictures** costs heat and battery: the core decodes up to 16 people's pictures in software, and
  Voice only hides them without stopping the decoding. Measured in the hands-on runs; a fix that changes the fork comes
  back to the owner.
- **Declining a group call** speaks for the owner alone in the core; whether the primary phone keeps ringing is
  checked in the plan. If it differs from this spec, the plan stops and asks the owner.
- **Leave on a call the owner started that others are still being rung for** may stop their ringing or only take the
  owner out; checked in the plan, and the owner is asked if it differs.
- **People who declined or never answered** may stay on the roster as rung; the plan checks how the core shows them.
- **A video call with no picture sent** (answered, started or joined through a link) depends on item 26's camera seam
  letting a video call run with the camera off from its first frame; checked on the fake core and on both phones
  (AC-5). If it cannot, the owner is asked before the build.
- **Rejoining a group call still running** from the Calls tab may start a new call rather than rejoin; the plan
  checks what WhatsApp does; Call back stays either way (spec question 4).

## Acceptance criteria

| ID | When | Then | Checked by |
|---|---|---|---|
| AC-1 | The group switch on, off, changed during a group call and during a group ring; restart; unlink | Default on; off gives item 25's phone-only notice, no group buttons, no group row button, the call link snackbar; a live or ringing call unchanged and nothing sent; the next call follows the switch; kept after restart; on again after unlink | View model tests on the fake core |
| AC-2 | The core starts, and the switch changes, with group calls on and off | The core is told before it connects and on each change | Bridge test; view model test |
| AC-3 | A group voice and video call rings: with a caller, without one, with people joining while it rings; a several-person call; phone locked, screen off, ZapFast in front, another app in front | The group's name and photo, "Maya is calling" or "Group call", "Maya and 3 others", "Group voice call"/"Group video call", "Experimental"; avatars and "3 in call" on the ringing screen only; no quick replies; the surfaces as item 25 | UI test on the fake core; screenshot tests |
| AC-4 | A call from a locked group: ringing, answered (voice and video), minimized, in picture-in-picture, missed; the Calls tab | "Locked chat" and the lock icon on every surface listed; no one's name or avatar anywhere; "Missed call · Locked chat" with no actions, not in the badge; no row on the Calls tab | View model and UI tests on the fake core |
| AC-5 | Answer a group voice and video call; start a group video call; join a video call link | Joined with the microphone on and the camera off; no camera permission asked; no frame from the owner's camera reaches the core | View model test on the fake core; hands-on on both phones |
| AC-6 | Decline; answered and declined elsewhere; the caller gives up; 2 minutes with no answer | Declined and logged; ringing stops, not missed; missed in both other cases | View model tests on the fake core |
| AC-7 | The group voice call screen with 1, 4 and 12 people, joined and rung mixed; people joining and leaving; each phase; held; rotation | The hero, the people row (joined in colour, rung dimmed with "Ringing"), "Calling…", "Ringing 6 people…", the count, animations (none with reduced motion), "On hold", no camera button; state kept | Screenshot tests light and dark, 200 % text, right to left; view model test |
| AC-8 | Tap the people row, then a row in the sheet | "In this call" with "You", joined people, then "Ringing" people; a row tap does nothing; the ongoing call notification reads "Family · 4 in call" | UI test |
| AC-9 | Leave; the last other person leaves; a started call nobody joins; the connection drops | "You left"; "Call ended" on "group_call_ended"; ZapFast hangs up after 2 minutes and shows "No answer"; "Connection lost"; each logged | View model tests on the fake core |
| AC-10 | The group top bar and Group info with the switch on and off; a left group, an announcement group, a community announcements group, a group with no members; not connected | Voice and Video shown only where listed; "Connect to WhatsApp to make a call" when not connected | UI test on the fake core |
| AC-11 | Tap Voice and Video in groups of 1, 6 and 40 members; Cancel; Call; two taps on Call; the members change while the dialog is open; a group call arrives while it is open | The dialog's words for each, "Your camera starts off." for video, the 32-person dialog with OK only; nothing sent on Cancel; one call started; the count from when it opened; the ringing screen takes over | UI test on the fake core |
| AC-12 | Starting a call: the 427 refusal; another refusal; a call already up | The 427 words, not the core's; item 25's snackbar; "You're already on a call"; no core text shown | View model test on the fake core |
| AC-13 | The Calls tab with group, several-person, call link and 1:1 rows; a group row's button and a tap on the row; a missed group call live, three from one group, voice and video with no caller, from a locked group; Call back and Message; the badge | The group icon; the several-person and call link rows with no button; the question dialog before calling; a row tap opens the chat; the notification's words, one per group with the count; Call back opens the dialog; Message opens the group; missed group calls in the badge | View model and UI tests on the fake core |
| AC-14 | Group video with 1 to 9 and with 17 pictures arriving; camera off for some; the owner turns their camera on and off; rotation; speaker and earpiece at the start | The grid layouts listed; avatars for camera-off people and past 16; the corner preview while on; no tap-to-swap; the camera permission asked at the first turn on; speaker for video, earpiece for voice | Screenshot tests light and dark; view model test; hands-on on both phones |
| AC-15 | Stalls: one grid tile, then three people's within a minute; Voice only; Show video | "Picture paused" after 2 s; the chip; avatars everywhere, the owner's camera unchanged; pictures back | View model test on the fake core |
| AC-16 | Picture-in-picture with one, two and no pictures arriving | The one person; the group photo and count; the return bar | UI test; hands-on |
| AC-17 | A call link tapped in a chat and chosen from another app; `/voice/`, `/audio/` and `/video/`; Join, Cancel, Leave while joining; a refused link; a malformed link; a call already up; the switch off | The sheet's words; nothing sent on Cancel; "Joining…" with Leave, then the screen with "Call link"; Leave cancels the join; "Couldn't join this call…"; a web link; "You're already on a call"; the switch-off snackbar | UI test on the fake core; hands-on with the owner's own link |
| AC-18 | The Quick Settings tile in each connection state, with ZapFast linked but not running, and not linked; the panel open while the state changes; Android binding it with ZapFast stopped | The second line by the rules in order, "Off" when the service is not running, "Not linked" first; lit only on "Connected"; it follows changes; binding starts neither the service nor the core; no name or count on it | Unit test of the state rules; process test; hands-on on both phones |
| AC-19 | Tap and long press the Quick Settings tile, unlocked, locked, app lock on; during a call | Tap opens ZapFast and closes the panel, after Android's unlock and app lock; long press opens Linked device behind app lock; nothing starts or stops the connection; a call does not change it | Hands-on on both phones |
| AC-20 | The group call screens, the grid, the ringing screen and the sheets | Screenshots approved by the owner (intent question 5) | Owner's review of the screenshot tests |
| AC-21 | "Add to Quick Settings" on Android 13+ and Android 12; tapped again once added | Android's prompt, and Android's own answer when already added; the steps sheet; never prompted unasked | UI test; hands-on |
| AC-22 | The bridge on sample data | Every command reaches the core; rosters, the caller, the link flag, several-person calls, the 427 refusal mapped from the core's text and tagged frames map; `Debug` shows no id, name, number or token | Rust unit tests in `zapfast-ffi` |
| AC-23 | The fork change under the `desktop` and `core` features | Desktop tests pass unchanged; in `core`, off until set, then on and off by the command at each place that reads it | The fork's Rust tests |
| AC-24 | Hands-on on the owner's phone (intent question 11) | Only with the one group the owner names for the run, every member told beforehand, and only a call link the owner makes for the run on the primary phone: ring, answer, decline, leave, start one call in that group, the 427 case if it happens, video with the camera off then on, join the link, heat and battery noted; no other group, link or call; no screenshot or recording of a real call | Hands-on checklist |
| AC-25 | Logs during every group call action and the Quick Settings tile | No id, name, number, link token or picture; the roster's counts only | Unit tests of `toString`s and the scrubber; logcat on the phone |
| AC-26 | TalkBack on the group screens, the grid, the sheets, the dialog and the Quick Settings tile | The labels and announcements as listed, at most one every 5 seconds | TalkBack check on the phone |
| AC-27 | Before slice C: a group video call rings; a group's top bar; a video row on the Calls tab; a video call link | The phone-only notice; no Video button; no button on the video row; "Open this video call link on your phone" | View model and UI tests on the fake core |
| AC-28 | Edge cases: a privacy-id person on the roster; more than 32 on a link's roster; the owner removed from the group during a call; the core not running when a group call arrives | "Unknown"; everyone shown, the grid scrolls; the call goes on and the buttons go after it; nothing rings here | View model tests on the fake core |

## Concerns

- **DESIGN** has no group call screen, grid or Quick Settings tile; this spec adds them in its own style (intent
  question 5). DESIGN VoiceCall's add-person button is left out (intent question 7). DESIGN is the owner's; it gets
  §11 lines only if the owner asks (spec question 11).
- **PRD F-CAL-9** says "join and receive"; this spec also starts calls (intent question 3). The PRD stays as the
  record of what was asked; the difference is recorded here (spec question 11).
- **Item 26** must let a video call run with the camera off from its first frame (slice C). Item 26's spec (PR 120)
  now carries it, so group video needs no second fork change.
- **Item 25's spec** says a group call rings on the phone only "until item 31"; this spec is that change, and item
  25's words stay true with the group switch off.
- **Item 28's** Settings › Notifications and Linked device screens get one row each; its documents are not edited
  here, and item 28's thread is told.
- **Overlaps** (checked 2026-12-24 on `main` and the open pull requests); none of their documents is edited here:
  - items 25 (plan part 1 merged in PR 112) and 26 (intent merged in PR 108) own ZapFast's call service, the call
    screens and the camera seam that this item extends;
  - their fork changes touch the same call files, so this item's fork change goes in after both;
  - step 3a owns the conversation's top bar;
  - item 22 (PR 99) owns Group info;
  - item 15 owns link handling;
  - item 28 owns the settings screens.

## Questions for the owner

1. **No quick replies on a group ring.** Decline-with-a-message would send the text to the whole group. Leave quick
   replies off a group's ringing screen and notification, Answer and Decline only? Recommendation: yes.
   **Answer (owner, 2026-12-24):** yes.
2. **Large groups.** WhatsApp's group calls ring up to 32 people (the plan confirms today's number). In a bigger
   group, show "Group calls can ring up to 32 people. Start this one on your phone, where you can pick who to ring."
   instead of calling? Recommendation: yes; the core cannot pick who to ring.
   **Answer (owner, 2026-12-24):** yes.
3. **The tile when ZapFast isn't running.** Show "Off" on the tile's second line when you or Android stopped ZapFast,
   with a tap opening ZapFast, which starts the connection as usual? Recommendation: yes; the notification has no word
   for it because it is gone then.
   **Answer (owner, 2026-12-24):** yes.
4. **Calling back a group call that is still going.** If the plan finds that Call back starts a new call rather than
   rejoining one still running, keep Call back on group rows anyway, with the question first? Recommendation: yes;
   WhatsApp rings everyone again, which the question already says.
   **Answer (owner, 2026-12-24):** yes.
5. **EGM review.** Run the EGM review on this spec before you accept it (installed for this session only)?
   Recommendation: run it, since group calls reach many real people and the fork changes.
   **Answer (owner, 2026-12-24):** yes.
6. **The waiting room for call links.** The core gives no sign that WhatsApp is holding the owner before letting them
   in. Drop "Waiting to be let in…" and show "Joining…" with Leave until the owner is in or the join fails?
   Recommendation: yes; showing it would need a second fork change.
   **Answer (owner, 2026-12-24):** yes.
7. **The camera in a group voice call.** The core cannot add video to a group voice call. Keep a group voice call
   voice only, with no camera button and no pictures? Recommendation: yes.
   **Answer (owner, 2026-12-24):** yes.
8. **The fork change's scope.** The bridge can read the core's existing 427 text. Keep the fork change to the group
   calls switch only? Recommendation: yes.
   **Answer (owner, 2026-12-24):** yes.
9. **Changing the group switch while a call rings.** Apply a change from the next call, a call ringing here included,
   and send nothing to WhatsApp? Recommendation: yes; taking a ring down here would need core support.
   **Answer (owner, 2026-12-24):** yes.
10. **Voice only.** Make Voice only hide other people's pictures only, leaving the owner's camera as they set it?
    Recommendation: yes; that is what intent question 6 offered.
    **Answer (owner, 2026-12-24):** yes.
11. **PRD and DESIGN.** Leave the PRD as the record of what was asked and DESIGN as it is, with the differences
    recorded under Concerns, and add DESIGN §11 lines only if you ask? Recommendation: yes.
    **Answer (owner, 2026-12-24):** yes.
12. **Fewer pictures to decode.** Add no fork command to choose which pictures the core decodes, and measure heat and
    battery in the hands-on runs instead? Recommendation: yes.
    **Answer (owner, 2026-12-24):** yes.
13. **A warning before a call.** Show no warning about the 427 refusal before a call, keeping the question every time
    and the plain words after a refusal? Recommendation: yes; the core says WhatsApp has the last word.
    **Answer (owner, 2026-12-24):** yes.

## Revisions

- 2026-12-24: drafted.
- 2026-12-24: the owner's answers recorded under each question (yes to all five, the EGM review included; "Proceed with your recommended options for all of them").
- 2026-12-24: EGM review run (stages 5 to 8); 55 fixes applied and spec questions 6 to 13 added with the owner's answers (yes to all eight; "Proceed with your recommended options for all of them").
- 2026-12-24: accepted by the owner ("Proceed with your recommended options for all of them").
