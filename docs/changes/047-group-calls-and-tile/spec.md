# Spec: group calls and the Quick Settings tile

**Status:** Draft
**EGM review:** not yet run (spec question 5)
**Triage:** [TR-075](../../triage.md) · **Intent:** [intent.md](intent.md) · **Written:** 2026-12-24
**From:** [PRD §9.13](../../../PRD.md#913-calls-cal) F-CAL-9; [PRD §9.18](../../../PRD.md#918-android-system-integration-sys)
F-SYS-6; [PRD §11.6](../../../PRD.md#116-calls); [TRD §7.10](../../../TRD.md#710-calls-f-cal-), T-13, T-14;
[DESIGN](../../design/DESIGN.md) §11 "VoiceCall", "VideoCall", "IncomingCall", "GroupInfo", "Calls";
[spec 040](../040-voice-calls/spec.md) (voice calls, accepted); intent 042 (video calls, accepted, PR 108);
[spec 006](../006-connection-service/spec.md) (the connection notification) · [build order](../../README.md#build-order)
item 31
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
phone. This spec lets ZapFast ring for, answer and start group voice and video calls, marked "Experimental", and join
`call.whatsapp.com` links, with a switch that puts back item 25's behaviour. Group calls join with the owner's camera
off. It also adds a ZapFast tile to Android's Quick Settings that shows the connection's state and opens ZapFast.

## Words used here

- **From [spec 040](../040-voice-calls/spec.md#words-used-here):** the owner, the core, the fork, the bridge, the fake
  core, the primary phone, this device, connected, running, a person's name (the F-CON-1 rule) and their first name,
  a call, the live call, the call's phase, the outcome, the call log, the Calls list, an Android call, a mobile call,
  the route, the call screen, the ringing screen, the ringing notification, the ongoing call notification, the
  phone-only notice, rings on the phone only, a privacy id, a locked chat, the two phones.
- **From intent 042 (item 26):** the camera seam, the camera button, the corner preview, picture-in-picture, the
  thermal steps.
- **A group call:** a WhatsApp call in a group chat, or one joined through a call link. **A 1:1 call** is any other.
- **The roster:** the core's list of the other people on a group call: who rang (the caller), and for each person
  whether WhatsApp counts them as joined or only rung, and whether their camera picture is arriving. The owner is not
  on it.
- **Joined** people are in the call; **rung** people are being asked and have not joined. A person who leaves drops
  off the roster.
- **A call link:** a `call.whatsapp.com/voice/…`, `/audio/…` or `/video/…` address. It belongs to no chat.
- **The group switch:** "Group calls (experimental)" in Settings › Notifications (intent question 2). **On** is the
  default.
- **The group call screen:** this spec's call screen for a group call, voice or video (below). **A tile** is one
  person's box in the video grid; **the Quick Settings tile** is always called that in full.
- **The 427 refusal:** WhatsApp's answer, code 427, when it has not turned on group calls from linked devices for this
  account.
- **Item N, change N:** the build order's lines and their folders, as spec 040 uses them. Item 26 is TR-076, change
  042; item 28 is TR-072, change 044.
- **Spec question N** is a question in this spec's "Questions for the owner"; **intent question N** is one in
  [the intent](intent.md).

## Decisions taken from the intent

- One fork change: group calls are turned on or off at run time by the app, in place of item 25's build-time off;
  it goes in after items 25 and 26's fork changes (intent question 1).
- "Experimental" on the group call screen and the ringing screen; the group switch, on by default; off, ZapFast
  behaves as item 25 left it (intent question 2).
- Voice and Video in a group's top bar and Group info, each asking first, with the 427 refusal in plain words (intent
  question 3).
- Calling a group back from the Calls tab and the missed group call notification, with the same question (intent
  question 4).
- ZapFast's own group call screens in Material 3 Expressive, approved by screenshot (intent question 5).
- Video included; every group call joins with the owner's camera off; stalled pictures fall back to the person's
  avatar (intent question 6).
- No add-person button (intent question 7).
- Call links open a "Join call?" sheet; no link is made here (intent question 8).
- The Quick Settings tile: "ZapFast", the state as its second line, lit only when connected, tap opens ZapFast, long
  press opens Linked device, no connection switch (intent question 9).
- The tile is offered only from a row on Linked device (intent question 10).
- Hands-on runs use one group the owner names, its members told, and only a call link the owner makes for the run
  (intent question 11).

## Slices

Plan part 1 is the fork change, the bridge, the data and the services; part 2 is the screens, once items 25 and 26
have planned theirs. Each slice works without the next.

- **Slice A, ringing and joining:** the fork change, the group switch, group calls ringing here, answering, declining,
  answered or declined elsewhere, the group voice call screen, leaving, missed group calls, locked groups. Needs items
  25's and this item's fork changes.
- **Slice B, starting a group call:** Voice and Video in the group's top bar and Group info, the confirmation, the
  427 refusal, group rows on the Calls tab calling back.
- **Slice C, group video:** the grid of tiles, the owner's camera, stalls, picture-in-picture. Needs item 26.
- **Slice D, call links:** links in messages and from other apps, the sheet, joining, the waiting room.
- **Slice E, the Quick Settings tile:** the tile service and the Linked device row. Runs on today's core, needs item
  28's Linked device screen for its row and long press, and can ship before slices A to D.

## What will change

### The group switch (slice A; intent question 2)

- **Where:** Settings › Notifications (item 28), under Missed calls: **"Group calls (experimental)"**, with the second
  line **"Ring, answer and join group calls here. Video may freeze."** On by default.
- **On:** everything below.
- **Off:** as item 25 left it. A group call rings on the phone only with the phone-only notice ("Group voice call ·
  answer on your phone", "Group video call · answer on your phone"); no call buttons in groups or Group info; group
  rows on the Calls tab have no call button; a call link shows the snackbar **"Group calls are off in ZapFast"** with
  **Settings**, which opens the switch.
- **Changing it during a group call** leaves that call as it is; the change applies from the next call. Changing it
  while a group call rings here takes that call down here only if turned off (it rings on the phone only from then).
- **Stored** in ZapFast's settings, not on WhatsApp; it survives restart and is reset to on by unlinking.

### Ringing for a group call (slice A)

- **As a 1:1 call rings** (spec 040, "Ringing"): the Incoming calls channel, the ringing notification, the ringing
  screen over the lock screen, Answer and Decline, the 2-minute limit. Item 25's rules for which app rings and for
  a second call while one is up apply unchanged (a second call rings on the phone only).
- **Who:** the title is the group's name and photo; the line under it says who rang: **"Maya is calling"**, by the
  F-CON-1 rule; with no caller on the roster, **"Group call"**. The state line is **"Group voice call"** or
  **"Group video call"**. Under it, the **"Experimental"** label (below).
- **Who else:** under the state line, up to three avatars of joined people and **"3 in call"**, or nothing while none
  has joined. It follows the roster while it rings.
- **No quick replies** (spec question 1): a group's ringing screen and notification have Answer and Decline only.
- **A locked group** (item 23): **"Locked chat"** and the `lock` icon in place of the group's name and photo, and no
  caller name and no avatars, on every surface below, as item 25 does for 1:1 calls.

### Answering and declining (slice A)

- **Answer** joins the call with the microphone on and the camera off, a voice or video call alike (intent question
  6). It needs the microphone as item 25 asks for it; a video call also needs the camera seam ready (item 26), not the
  camera permission, since no picture is sent until the owner turns the camera on.
- **Decline** sends WhatsApp's decline: this device and the owner's other devices stop ringing; the call goes on for
  the others (assumption, checked in the plan; see Risks). It is logged as declined.
- **Answered or declined on the primary phone or another device:** ringing stops here, as for a 1:1 call.
- **The caller gives up, or nobody answers for 2 minutes:** a missed group call (below).

### The group call screen, voice (slice A; intent question 5)

DESIGN has no group call screen. This one is built from VoiceCall with ZapFast's own Material 3 Expressive parts; the
owner approves its screenshots (AC-20).

- **Top:** the group's name, then the state line, then the **Experimental** label: a small tonal chip with the
  `science` icon and the word "Experimental". TalkBack reads it once, after the name: "Experimental".
- **Hero:** the group's photo in the hero shape of VoiceCall, breathing with the loudness of the sound arriving, as
  item 25's hero does. With no group photo, the group's initials in the hero shape.
- **People row:** under the hero, a row of avatars with first names below, joined people first in the roster's order,
  then rung people. Joined ones are in full colour; rung ones are dimmed to 38 % with **"Ringing"** under the name. It
  scrolls sideways when it does not fit. A person joining or leaving animates in or out (item 29's motion rules;
  none with reduced motion).
- **Count:** the state line reads, by phase: **"Ringing 6 people…"** (a call the owner started, before anyone joins),
  **"Connecting…"**, then **"4 in call · 12:04"** (joined people plus the owner, then the call's length), **"On
  hold"** as item 25 says.
- **In this call:** tapping the people row opens a sheet titled **"In this call"** listing joined people, then
  **"Ringing"** people, each by the F-CON-1 rule; for a person who is a contact, a tap closes the sheet and opens
  nothing else (the call screen stays). The owner is listed first as **"You"**.
- **Controls:** item 25's bottom bar: mute, the route chip and its sheet, the camera button (slice C; hidden for a
  voice call until slice C ships), and **Leave** in place of End, with the `call_end` icon and the error colour. No
  add-person button (intent question 7), no more button.
- **The rest from item 25:** the screen staying on, the ear rule, minimize, the ongoing call notification ("Family ·
  4 in call"), the status bar chip, the return bar, hold for a mobile call, the "Answered on another device" words.

### Leaving and the end (slice A)

- **Leave** takes the owner out; the call goes on for the others. The screen shows **"You left"** for 2 seconds and
  closes. The call is logged with its length.
- **When the last other person leaves,** the call ends for the owner: **"Call ended"** for 2 seconds, as item 25.
  (Whether WhatsApp ends it or the core must: checked in the plan.)
- **A call the owner started that nobody joins** ends after the core's 2-minute ring limit with **"No answer"**.
- **The connection drops:** as item 25, "Connection lost".

### Starting a group call (slice B; intent question 3)

- **Where:** **Voice** (`call`) and **Video** (`videocam`) buttons in a group's top bar (step 3a's top bar, where item
  25 put the 1:1 call button and item 26 the video button) and Voice and Video in Group info (item 22's place for
  them).
- **Not shown** with the group switch off, in a group the owner has left, in an announcement group where the owner
  cannot send, in a community's announcements group, in a group with only the owner, or while not connected (then the
  buttons show and the tap gives item 25's "Connect to WhatsApp to make a call").
- **The question, every time:** a dialog **"Call Family?"** with **"This rings its 6 members."** (members other than
  the owner; **"This rings 1 member."** for one) and **Call** and **Cancel**. For a video call the title is **"Video
  call Family?"** and the text adds **"Your camera starts off."**. Nothing is sent before Call.
- **Large groups** (spec question 2): in a group with more than 32 people with the owner, the dialog says **"Group
  calls can ring up to 32 people. Start this one on your phone, where you can pick who to ring."** with **OK** only.
  (The plan confirms WhatsApp's current limit and uses it.)
- **After Call:** the group call screen opens with "Ringing 6 people…".
- **The 427 refusal:** the screen closes and a snackbar says **"WhatsApp hasn't turned on group calls from linked
  devices for your account yet. Ask someone in the group to call, and answer here."** The core's own text for it,
  which says "from a computer", is not shown.
- **Any other refusal:** item 25's snackbar for a call that could not be placed; the core's error text is not shown.
- **A call already up:** item 25's "You're already on a call".

### The Calls tab and missed group calls (slice B and slice A; intent question 4)

- **Group rows** (item 25 lists them already): the group's name and photo, with the `group` icon after the outcome
  icon. Their button calls the group back the way the call was made (voice or video, item 26's rule), through the
  same question as "Starting a group call". A tap on the row opens the group's chat (item 25).
- **Call link rows:** **"Call link"** with the `link` icon and no call button; a tap does nothing (the core cannot
  rejoin a link from the log).
- **A missed group call notification** (item 25's Missed calls channel): title the group's name; text **"Missed
  group voice call from Maya"** or **"Missed group video call from Maya"**, or **"Missed group voice call"** with no
  caller. **Call back** opens ZapFast to the question dialog (a notification button cannot ask); **Message** opens
  the group's chat. One notification per group with the count, as item 25 does per chat. A locked group's is "Missed
  call · Locked chat" with no actions.
- **The badge** counts missed group calls as missed calls (item 25).

### Group video (slice C; intent question 6)

- **The owner's camera starts off** in every group call, even a group video call and a video call link. No picture of
  the owner leaves the phone until they tap the camera button. The camera permission is asked then (item 26's rule).
- **The grid:** when at least one other person's picture is arriving, the screen shows a grid of tiles in place of the
  hero, one per joined person, the owner not included:
  - 1 person: one tile filling the screen; 2: two stacked (side by side in landscape); 3 or 4: 2 by 2; 5 or 6: 2 by
    3; 7 or more: 2 columns that scroll, 6 visible at a time.
  - Each tile is a rounded rectangle (16 dp corners, 4 dp gaps) with the person's first name at the bottom on a scrim,
    and the `mic_off` icon when they muted (when the core reports it; otherwise no icon).
  - A person whose camera is off shows their avatar in the tile on the surface colour.
- **The owner's picture** is item 26's corner preview while their camera is on, draggable as item 26 says; tapping it
  does not swap (a group has no single big picture).
- **A stalled picture** (intent question 6): a tile whose picture has not changed for 2 seconds while the person's
  video is on shows their avatar with **"Picture paused"** until frames come again. When 3 or more stalls happen within
  a minute, a chip above the controls offers **"Video is choppy · Voice only"**; tapping it hides every arriving
  picture for the rest of the call (tiles show avatars) and turns the owner's camera off. **Show video** on the same
  chip turns pictures back on.
- **Picture-in-picture** (item 26's rule for leaving the screen): it shows the picture of the one person whose camera
  is on when exactly one is; otherwise the group's photo with "4 in call". Mute and Leave buttons. With no picture
  arriving, the voice call's return bar is used instead, as item 26 does for a voice call.
- **The thermal steps and quality caps** are item 26's and apply to the owner's camera unchanged.
- **Speaker first:** a group video call starts on the speaker (item 26's route rule); a group voice call on the
  earpiece (item 25).

### Call links (slice D; intent question 8)

- **Where they open:** a `call.whatsapp.com` link tapped in a message (item 15's link handling sends it here), and one
  chosen from another app: ZapFast joins Android's link chooser for `https://call.whatsapp.com/…` as item 15 does for
  `wa.me` (verified links are not claimed; Android shows the chooser).
- **The sheet:** **"Join voice call?"** or **"Join video call?"**, the text **"People you don't know may be on this
  call. Your camera starts off."** (the second sentence for video only), **Join** and **Cancel**. Nothing is sent
  before Join.
- **Join** opens the group call screen with **"Joining…"**. The call service may hold the owner in its waiting room;
  the screen then reads **"Waiting to be let in…"** with Leave. Once in, the people row and the count show as for any
  group call; the name line reads **"Call link"** and the hero shows the `link` icon.
- **A link that cannot be joined** (expired, refused, the call ended): the screen closes with a snackbar **"Couldn't
  join this call. The link may have expired."**; the core's error text is not shown.
- **A malformed link** is treated as an ordinary web link (item 15).
- **A call already up:** "You're already on a call", and the sheet does not open.
- **With the group switch off:** "Group calls are off in ZapFast" with Settings (above).
- **Making a call link** is not offered (the core cannot).

### The Quick Settings tile (slice E; intent questions 9 and 10)

- **What it shows:** label **ZapFast**; the `bolt` icon (the connection notification's); the second line is the
  connection notification's title by spec 006's table, first row that applies: **"Can't connect. Tap to open"**,
  **"Logged out"**, **"Connected"**, **"Waiting for network"**, **"Not linked"**, **"Connecting…"**. The strings are
  the same resources the notification and the chat list use.
- **When ZapFast is not running** (the owner stopped it, or Android did, while linked): the second line is **"Off"**
  (spec question 3).
- **Lit** (Android's active state) only when "Connected"; otherwise inactive, never unavailable, so a tap always works.
- **Live:** while the Quick Settings panel is open, the tile follows changes of state.
- **Tap:** opens ZapFast's main screen and closes the panel. With the phone locked, Android asks for the unlock first.
  App lock (item 23) then asks as usual. The tap starts nothing itself: opening ZapFast starts the connection as an
  open always does.
- **Long press:** opens Settings › Linked device (item 28), behind app lock.
- **No switch:** the tile never starts, stops or reconnects the connection.
- **Privacy:** the tile shows only the state, never a name, number, message or count; it is safe on the lock screen.
- **Adding it** (intent question 10): Linked device gets a row **"Add to Quick Settings"** with the text **"See
  ZapFast's connection in one swipe."**
  - On Android 13 and later, the row shows Android's own "Add tile" prompt. Once added, the row reads **"Added to
    Quick Settings"** and is not tappable; removing the tile from the panel brings the row back.
  - On Android 12, the row opens a sheet with the steps: **"Swipe down twice, tap the pencil, then drag ZapFast into
    your tiles."** with OK.
  - ZapFast never shows the prompt unasked.

### Permissions

- None new. The tile needs no permission. Group calls use items 25 and 26's microphone, camera, Telecom, foreground
  service and full-screen notification rules unchanged; the camera is asked only when the owner turns it on.

### Accessibility

- The ringing screen and the call screen read the group's name, then "Experimental", then the state line and the
  count. The people row is one TalkBack element: "4 in call: Maya, Sam, Ade. Ringing: Lin. Double-tap to see
  everyone."; each tile reads "Maya, camera on" or "Maya, camera off", and "picture paused" when stalled.
- People joining and leaving are announced politely, at most one announcement every 5 seconds ("Sam joined", "Sam
  left", "2 people joined").
- The question dialog, the call link sheet and the "Add to Quick Settings" row follow DESIGN §6's dialog and list
  rules. Haptics as item 25 (`CONFIRM` on Call and Join).
- The Quick Settings tile's label and second line are its content description; Android reads its state.

### Bridge (module 10)

What a caller sees; the plan says how.

- **Commands:** turn group calls on or off in the core (sent at every core start, before it connects, and when the
  group switch changes); start a call in a group chat, voice or video; join a call link by its token, voice or video,
  and cancel it while joining; turn the owner's camera on and off (item 26's); the rest as item 25.
- **Events:** the live call gains its roster (the caller, and each person's chat id, joined and video flags) and
  whether it came from a call link; the 427 refusal as its own event, apart from other refusals; a joined call link
  waiting to be let in; each remote video frame tagged with whose it is (none for a 1:1 call).
- **The call log** entries keep item 25's group flag and add whether the call was through a link.
- **The core's refusal and error texts** are mapped to this spec's words and never shown as they are.
- **The fake core** does each of these: rosters that grow and shrink, rung people joining, the caller missing, the
  427 refusal, a link's waiting room, a link refused, per-person frames and stalls, and the switch in both positions.

### The fork change (module 10; intent question 1)

One fork pull request, rebased on items 25 and 26's and going in after them:

- **A run-time switch for group calls:** in place of item 25's build-time `GROUP_CALLS_ENABLED =
  cfg!(feature = "desktop")`, the core reads a switch the app sets through a new command. Its default is off in the
  `core` build and on in the `desktop` build, so desktop behaviour is unchanged and the core is off until the app says
  otherwise. Every place that reads the switch today (starting, ringing, answering, joining links) reads it the same
  way. The tests' per-thread override stays.
- **The 427 refusal reaches the bridge** as its own error kind rather than only as the desktop's text.
- **Nothing else:** the roster, the caller, the link flag, the waiting room and per-person frames are in the core
  already and are carried by the bridge.

## What will not change

- **1:1 calls** as items 25 and 26 build them, including the phone-only rules for a second call and for ringing off.
- **The connection service** (change 006) and its notification. The tile only reads the same state.
- **The call rows in conversations** and the chat list's call lines.
- **Adding someone to a running call,** making call links, picking who to ring in a large group: not offered.
- **Screen sharing, reactions in a call, raising a hand:** not offered (the core has none).
- **Group Info's other actions** (item 22): unchanged; Voice and Video are added beside them.
- **Nothing from a call is recorded or stored;** no picture of a real call goes into a screenshot or a test.

## Rules and edge cases

- **Two taps** on Call in the dialog, on Join or on Answer: one action.
- **The roster changes during the dialog** (a member added or removed): the count is the group's members when the
  dialog opened; WhatsApp rings the current members.
- **A group call arrives while the question dialog is open:** the ringing screen takes over and the dialog closes.
- **A person on the roster with only a privacy id:** "Unknown" (F-CON-1); someone not saved: "~Ada" or their number.
- **More than 32 on the roster** (a call link): the people row and the grid show everyone; the grid scrolls.
- **The owner is removed from the group during the call:** the call goes on (WhatsApp's rule); the group's buttons go
  away after it.
- **The core is not running** when a group call arrives: nothing rings here, as item 25.
- **The group switch is off and a call link is tapped in a chat:** the snackbar, nothing sent.
- **Rotation and folding:** the group call screen, the grid and the sheet keep their state.
- **The Quick Settings tile with ZapFast uninstalled or its data cleared:** Android removes it; nothing to do.
- **The tile during a call:** it shows the connection's state only; calls do not change it.
- **Logs:** each action logs its kind, phase, outcome and the roster's counts only: no id, name, number, call link
  token or picture (PRD F-SEC-8). Call link tokens are masked by the bridge's scrubber as call ids are (item 25).

## Alternatives considered

- **Join only, never start** (the PRD's "join and receive"): rejected by the owner (intent question 3); starting is
  one dialog away and the confirmation keeps it safe.
- **The camera on at the start, as item 26 does for 1:1 video:** rejected (intent question 6); a group may hold people
  the owner does not expect, and the core's video freezes in groups.
- **Keeping group calls off in the build and turning them on with a rebuild:** rejected (intent question 1); the
  switch lets the owner turn them off when they misbehave.
- **The tile starting and stopping the connection:** rejected (intent question 9); a stopped connection is how
  messages are missed, and Android's own tile list is the wrong place for it.
- **Quick replies on a group ring:** rejected in this spec (spec question 1); a text to a whole group for a missed
  call is rarely wanted.
- **A big picture for the loudest person** (WhatsApp's speaker view): not possible here; the core reports no per-person
  loudness. A grid is used.

## Risks and limits

- **A group call reaches every member** and their devices; a call link reaches strangers. The confirmation and the
  sheet guard every start; hands-on runs follow AC-24.
- **WhatsApp may refuse group calls from linked devices** (the 427 refusal) for this account; then only answering
  works. Accepted; the words say so.
- **Group video freezes** on the desktop app's test without video FEC. Limited by camera off at the start, the stall
  fallback and the Voice only chip; accepted as "Experimental".
- **Declining a group call** may stop only this device's ringing, or every device's, or decline the call for all;
  the plan checks what the core's decline sends on a group offer and the spec's words are corrected if it differs.
- **Answering a video group call with no picture sent** depends on item 26's camera seam letting a video call run
  with the camera off from its first frame; the plan checks it on the fake core and on both phones (AC-14). If it
  cannot, the owner is asked before the build.
- **The core joins a call link's video call only with a video path** (it refuses one without); item 26's seam must be
  ready even with the camera off. Checked in the plan.
- **Rejoining a group call still running** from the Calls tab may start a new call rather than rejoin; the plan
  checks what WhatsApp does and the spec's words are corrected.
- **The Quick Settings tile** may show "Connecting…" for a moment when Android binds it before the core reports; it
  follows the state once the core does. Accepted.

## Acceptance criteria

| ID | When | Then | Checked by |
|---|---|---|---|
| AC-1 | The group switch on, off, changed during a group call and during a group ring; restart; unlink | Default on; off gives item 25's phone-only notice, no group buttons, no group row button, the call link snackbar; a live call unchanged; a ring taken down here when turned off; kept after restart; on again after unlink | View model tests on the fake core |
| AC-2 | The core starts, and the switch changes, with group calls on and off | The core is told before it connects and on each change | Bridge test; view model test |
| AC-3 | A group voice and video call rings: with a caller, without one, with people joining while it rings; phone locked, screen off, ZapFast in front, another app in front | The group's name and photo, "Maya is calling" or "Group call", "Group voice call"/"Group video call", "Experimental", avatars and "3 in call"; no quick replies; the surfaces as item 25 | UI test on the fake core; screenshot tests |
| AC-4 | A call from a locked group: ringing, answered, missed | "Locked chat" and the lock icon, no caller and no avatars; "Missed call · Locked chat" with no actions | View model test on the fake core |
| AC-5 | Answer a group voice call and a group video call | Joined with the microphone on and the camera off; no camera permission asked; no frame from the owner's camera reaches the core | View model test on the fake core; hands-on |
| AC-6 | Decline; answered and declined elsewhere; the caller gives up; 2 minutes with no answer | Declined and logged; ringing stops, not missed; missed in both other cases | View model tests on the fake core |
| AC-7 | The group voice call screen with 1, 4 and 12 people, joined and rung mixed; people joining and leaving; each phase; held; rotation | The hero, the people row (joined in colour, rung dimmed with "Ringing"), the count words, animations (none with reduced motion), "On hold"; state kept | Screenshot tests light and dark, 200 % text, right to left; view model test |
| AC-8 | Tap the people row | "In this call" with "You", joined people, then "Ringing" people | UI test |
| AC-9 | Leave; the last other person leaves; a started call nobody joins; the connection drops | "You left"; "Call ended"; "No answer" after 2 minutes; "Connection lost"; each logged | View model tests on the fake core |
| AC-10 | The group top bar and Group info with the switch on and off; a left group, an announcement group, a community announcements group, a group of one; not connected | Voice and Video shown only where listed; "Connect to WhatsApp to make a call" when not connected | UI test on the fake core |
| AC-11 | Tap Voice and Video in a group of 1, 6 and 40 people; Cancel; Call; two taps on Call | The dialog's words for each, "Your camera starts off." for video, the 32-person dialog with OK only; nothing sent on Cancel; one call started | UI test on the fake core |
| AC-12 | Starting a call: the 427 refusal; another refusal; a call already up | The 427 words, not the core's; item 25's snackbar; "You're already on a call"; no core text shown | View model test on the fake core |
| AC-13 | The Calls tab with group, call link and 1:1 rows; a group row's button; a missed group call live, three from one group, with no caller, from a locked group; Call back and Message | The group icon; the call link row with no button; the question dialog before calling; the notification's words, one per group with the count; Call back opens the dialog; Message opens the group | View model and UI tests on the fake core |
| AC-14 | Group video with 1 to 9 pictures arriving; camera off for some; the owner turns their camera on and off; rotation | The grid layouts listed; avatars for camera-off people; the corner preview while on; no tap-to-swap; the camera permission asked at the first turn on | Screenshot tests light and dark; view model test; hands-on on both phones |
| AC-15 | Stalls: one tile, then three in a minute; Voice only; Show video | "Picture paused" after 2 s; the chip; avatars everywhere and the owner's camera off; pictures back | View model test on the fake core |
| AC-16 | Picture-in-picture with one, two and no pictures arriving | The one person; the group photo and count; the return bar | UI test; hands-on |
| AC-17 | A call link tapped in a chat and chosen from another app; voice and video; Join, Cancel; the waiting room; a refused link; a malformed link; a call already up; the switch off | The sheet's words; nothing sent on Cancel; "Joining…", "Waiting to be let in…", then the screen with "Call link"; "Couldn't join this call…"; a web link; "You're already on a call"; the switch-off snackbar | UI test on the fake core; hands-on with the owner's own link |
| AC-18 | The Quick Settings tile in each connection state and with ZapFast not running; the panel open while the state changes | The second line from spec 006's table, "Off" when not running; lit only on "Connected"; it follows changes | Unit test of the state rules; hands-on on both phones |
| AC-19 | Tap and long press the tile, unlocked, locked, app lock on | Tap opens ZapFast and closes the panel, after Android's unlock and app lock; long press opens Linked device behind app lock; nothing starts or stops the connection | Hands-on on both phones |
| AC-20 | The group call screens, the grid, the ringing screen and the sheets | Screenshots approved by the owner (intent question 5) | Owner's review of the screenshot tests |
| AC-21 | "Add to Quick Settings" on Android 13+ and Android 12; added, then removed | Android's prompt; the steps sheet; "Added to Quick Settings" not tappable; the row back after removal; never prompted unasked | UI test; hands-on |
| AC-22 | The bridge on sample data | Every command reaches the core; rosters, the caller, the link flag, the waiting room, the 427 refusal and tagged frames map; `Debug` shows no id, name, number or token | Rust unit tests in `zapfast-ffi` |
| AC-23 | The fork change under the `desktop` and `core` features | Desktop tests pass unchanged; in `core`, off until set, then on and off by the command at each place that reads it; the 427 refusal has its own kind | The fork's Rust tests |
| AC-24 | Hands-on on the owner's phone (intent question 11) | Only with the one group the owner names for the run, every member told beforehand, and only a call link the owner makes for the run on the primary phone: ring, answer, decline, leave, start one call in that group, the 427 case if it happens, video with the camera off then on, join the link; no other group, link or call; no screenshot or recording of a real call | Hands-on checklist |
| AC-25 | Logs during every group call action and the tile | No id, name, number, link token or picture; the roster's counts only | Unit tests of `toString`s and the scrubber; logcat on the phone |
| AC-26 | TalkBack on the group screens, the grid, the sheets, the dialog and the tile | The labels and announcements as listed, at most one every 5 seconds | TalkBack check on the phone |

## Concerns

- **DESIGN** has no group call screen, grid or tile; this spec adds them in its own style (intent question 5). DESIGN
  VoiceCall's add-person button is left out (intent question 7). The plan adds DESIGN §11 lines for the group call
  screen, the grid and the call link sheet.
- **PRD F-CAL-9** says "join and receive"; this spec also starts calls (intent question 3, owner's yes). The plan
  updates the PRD's line.
- **The intent** names item 26 as TR-070; item 26 was renumbered TR-076. Corrected in the intent's revisions here.
- **Item 25's spec** says a group call rings on the phone only "until item 31"; this spec is that change, and item
  25's words stay true with the group switch off.
- **Item 28's** Settings › Notifications and Linked device screens get one row each; its documents are not edited
  here, and item 28's thread is told.
- **Overlaps** (checked 2026-12-24 on `main` and the open pull requests): items 25 (PR 112) and 26 (PR 108) own the
  call service, the call screens and the camera seam that this item extends, and their fork changes touch the same
  call files, so this item's fork change goes in after both; step 3a owns the conversation's top bar; item 22 (PR 99)
  owns Group info; item 15 owns link handling; item 28 owns the settings screens. None of their documents is edited
  here.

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

## Revisions

- 2026-12-24: drafted.
- 2026-12-24: the owner's answers recorded under each question (yes to all five, the EGM review included; "Proceed with your recommended options for all of them").
