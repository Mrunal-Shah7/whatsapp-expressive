# Spec: video calls

**Status:** Accepted (owner, 2026-12-24)
**EGM review:** spec 2026-12-24: 2 blocker, 42 major, 37 nit; 76 fixed, 1 contested, 0 escalated, 4 declined
**Triage:** [TR-076](../../triage.md) · **Intent:** [intent.md](intent.md) · **Written:** 2026-12-24
**From:** [PRD §9.13](../../../PRD.md#913-calls-cal) F-CAL-6, and the video parts of F-CAL-2, F-CAL-3 and F-CAL-5;
[PRD §11.6](../../../PRD.md#116-calls); [TRD §7.10](../../../TRD.md#710-calls-f-cal-) "Video", T-02, T-12, T-14,
§4 (`CameraSource`), TR-4; [DESIGN](../../design/DESIGN.md) §6 "Call controls", §7 (haptics), §11 "VideoCall",
"VoiceCall", "IncomingCall", "Calls", §12 (sample data), `screens/VideoCall-*.png`;
[spec 040](../040-voice-calls/spec.md) (item 25, accepted) · [build order](../../README.md#build-order) item 26
**Modules:** [06 Calls](../../system-review/06-calls.md),
[08 Notifications and system integration](../../system-review/08-notifications-and-system.md),
[03 Conversation and messaging](../../system-review/03-conversation-and-messaging.md),
[04 Media, voice and expressions](../../system-review/04-media-voice-and-expressions.md),
[05 Chat info, groups and contacts](../../system-review/05-chat-info-groups-and-contacts.md),
[02 Chat list and organization](../../system-review/02-chat-list-and-organization.md),
[10 Platform](../../system-review/10-platform.md)

<!-- Status becomes: Accepted (owner, YYYY-MM-DD) | Superseded by change NNN.
     EGM review becomes the result line written by the egm-gate skill, or: skipped (role, YYYY-MM-DD): reason.
     It must be one of those two before the status is Accepted.
     Behaviour as a user or caller sees it. How to build it belongs in plan.md. -->

## Summary

Once item 25 is built, every WhatsApp video call still has to be taken on the primary phone. This spec lets ZapFast
place, ring for and answer 1:1 video calls: the other person's picture fills the screen, the owner's own camera shows
in a corner preview that can be dragged and swapped, the camera can be switched and turned off, a voice call can turn
into a video call and back, and leaving the call screen shrinks the call into a picture-in-picture window. The
picture's size follows the network and steps down from moderate heat. Everything item 25 decided for voice (ringing,
answer and decline, quick replies, locked chats, the Calls tab, missed calls, mobile calls) applies to video calls
unchanged, except where this spec says otherwise.

## Words used here

- **From [spec 040](../040-voice-calls/spec.md#words-used-here):** the owner, the core, the fork, the bridge, the
  fake core, the primary phone, this device, connected, a person's name and their first name, the test contact chat,
  the two phones, items and changes, running, a call, the live call, the call's phase, the outcome, the call log, an
  Android call, a mobile call, the route, the ringing screen, the quick replies, the ringing notification, the
  ongoing call notification, the phone-only notice, rings on the phone only, a locked chat, design words, step 3a
  (the conversation screen's overhaul) and step 3b (the app shell's overhaul).
- **From spec 040's body:** **the return bar** ("Return to call · 2:14", [Leaving the call
  screen](../040-voice-calls/spec.md#leaving-the-call-screen-slice-a)); **the status bar chip** (Android's ongoing
  call chip, same section); **the hold** ([Mobile calls](../040-voice-calls/spec.md#mobile-calls-slice-a-f-cal-4)):
  while the owner takes a mobile call, ZapFast mutes the owner through the core and stops playing the other person's
  sound; the other person sees the owner as muted and is not told about the hold; **the sound notes** ("No sound is
  arriving from {first name}", "{first name}'s audio isn't getting through").
- **The call screens:** **the voice call screen** is item 25's call screen (DESIGN §11 VoiceCall); **the video call
  screen** is DESIGN §11 VideoCall. "The call screens" means both.
- **A call placed or offered with video:** how the call began. **A call with a camera on:** its state now. The
  table under "The video call screen" says which screen each state shows.
- **The owner's camera:** the phone's front or back camera, opened by ZapFast. **Wanted on:** the owner has turned it
  on (by placing or answering a video call, the camera button or **Switch**) and nothing has turned it off since
  (below). **Sending:** frames from it are going to the other person. **Their camera:** the other person's camera as
  their phone says it is (on or off). **Their picture:** what arrives from it.
- **The big picture** fills the screen; **the corner preview** is the small rounded one.
- **Picture-in-picture (PiP):** Android's small floating window that keeps showing a call while the owner uses
  something else. **The call window:** the Android window (task) the call screens run in, apart from ZapFast's main
  window.
- **The phone's heat level:** what Android reports as the phone's thermal status: none, light, moderate, severe,
  critical, emergency or shutdown.
- **A step:** one of the core's three picture sizes, 480p, 540p and 720p (the short side of the picture), which the
  core moves between as the network allows. **The cap** is the largest step ZapFast lets the core use; the frame rate
  is the rate at which the app hands frames over.
- **Asking to switch** (or **an ask**): the owner turning the camera on in a call where neither camera is on, which
  asks the other person to switch to video. **A switch request:** the other person doing the same.
- **The desktop build:** the core is also a desktop app; its `desktop` feature builds that app, and this repository
  builds it with the `core` feature only.
- **EGM review:** the Elephant-Goldfish-Model document review (egm-gate skill).
- **Spec question N** is a question in this spec's "Questions for the owner"; **intent question N** is one in
  [the intent](intent.md); **item 25's spec question N** is one in [spec 040](../040-voice-calls/spec.md); **review
  item EN** is one of the EGM review's grouped points, recorded in Revisions.

## Decisions taken from the intent

- The app opens the camera (CameraX) and hands the core its frames; the core hands back the other person's picture
  as raw planes for the phone's GPU to draw. This is the item's one fork change, rebased on item 25's two (intent
  question 1).
- A video call button sits beside the voice call button on the conversation's top bar, in contact info and on each
  New call row; a Calls row calls back the way the call was made (intent question 2).
- Answer turns the camera on; no camera opens while the phone rings; no "answer with camera off" choice on the
  ringing screen (intent question 3).
- In a voice call, the camera button asks to switch; a switch request shows **Switch** and **Not now**; with both
  cameras off the voice call screen shows (intent question 4).
- PiP for video calls only, with Mute and End, showing their picture only; the camera keeps sending in PiP and stops
  when PiP is closed or the screen goes off (intent question 5).
- The cap is 540p at 25 frames a second; 480p at moderate heat; 480p at 15 frames a second at severe; the camera off
  with a note at critical. "HD" shows when their picture is 720p or more. The plan measures both phones and may raise
  the cap (intent question 6).
- The corner preview is draggable, snaps to corners, starts on the front camera, is mirrored for the front camera,
  and a tap swaps it with the big picture (intent question 7).
- The camera permission is asked at the first video call placed, answered or switched to; refused, the call goes on
  without the owner's camera, with a snackbar (intent question 8).
- A video call starts on the speaker or a headset, keeps the screen on, does not use the proximity sensor on the
  video call screen, and follows the phone's rotation (intent question 9).
- Hands-on runs only with the test contact chat named for the run, the person told first; no picture of a real call
  is kept (intent question 10).

## Slices

The plan orders the build by its part 1 (bridge, camera, renderer, service and the fork change) and part 2 (screens);
within those, these slices say what can ship together, each working without the next. All need item 25 built and the
fork change.

- **Slice A, placing a video call:** the camera, the picture renderer, the call window, the video call screen, the
  corner preview, switch camera, camera on and off, the route and the screen rules, the camera permission, the video
  call buttons, the hold, locked chats, accessibility.
- **Slice B, ringing and answering:** video offers taken off the phone-only path, "Incoming video call" on the
  ringing notification and screen, Answer with the camera on.
- **Slice C, switching:** asking to switch, switch requests, Switch and Not now, back to the voice call screen.
- **Slice D, picture-in-picture.**
- **Slice E, heat:** the cap's steps by heat level, the critical note, the measurements that may raise the cap.

## What will change

### Placing a video call (slice A, F-CAL-2)

- **Where:** a video call button (`videocam`, spoken "Video call") beside the voice call button, after it: on the
  conversation's top bar of a 1:1 chat (step 3a's top bar), in contact info's action group as **Video** after
  **Voice** (the slot [item 21](../036-contacts-and-new-chat/spec.md) keeps), and on each row of New call. Groups,
  the "You" chat, broadcasts and channels have none, as for voice.
- **The Calls list:** each 1:1 row's button calls back the way that call was made: `call` for a voice call, `videocam`
  (spoken "Video call") for a video call. A call that turned into a video call (either camera on at some point) is a
  video call there (assumption: the core's call log marks such a call as video; the plan checks the log entry, and
  if it does not, the row shows what the core logs).
- **Every rule item 25 states for the voice button holds:** one live call at a time ("You're already on a call"), a
  blocked person ("Unblock {first name} to call them"), not connected ("Connect to WhatsApp to make a call"), two quick
  taps place one call, the core's refusals mapped to those snackbars.
- **The permissions** are asked before placing (below). With the camera refused, a voice call is placed instead,
  since the owner's camera was the point of the call.
- **A tap** opens the video call screen at once, as the state table below says: the owner's camera full screen, the
  name and **"Calling…"**, then **"Ringing…"**, then **"Connecting…"** once answered.
- **End before it connects,** and how it ends: item 25's rules and end words, on the video call screen.

### The camera (slice A)

- **Starts on the front camera** in every call. The switch-camera badge on the corner preview (`cameraswitch`, spoken
  "Switch camera") moves between the front and back cameras; a phone with only one camera has no badge. Switching
  keeps the camera wanted on, and the other person is not told the camera went off.
- **The owner's own view** of the front camera is mirrored, as a mirror is; the back camera is not. The other person
  always sees the picture the right way round.
- **The owner's camera is shown from the camera directly,** not from what the core sends, so the corner preview has
  no delay.
- **When the owner's camera sends:** only while all four hold:
  1. it is wanted on;
  2. the video call screen or the PiP window is on screen;
  3. the call is not held;
  4. the heat level is below critical.
- **What turns "wanted on" off:** the camera button, an ask that lapses (below), critical heat, another app taking
  the camera, and the call ending. After each, the owner turns the camera on again with the camera button.
- **What stops sending only for a while:** the screen turning off, the PiP window closed, ZapFast leaving the screen
  without PiP, the hold. When the call screen or PiP window is on screen again (going back to the call by the
  ongoing call notification, the status bar chip or the return bar; the screen turning on with the video call
  screen over the lock screen; the hold ending while the call screen shows), it sends again on the camera last used.
  The camera never opens while neither the call screen nor the PiP window is on screen.
- **Every change in sending** reaches the core as the camera on or off command, so the other person sees the owner's
  camera go off and on (their app may show the call as voice meanwhile). Frames merely not arriving never tell them.
- **Which screen shows, the route and the proximity sensor** follow "wanted on" and their camera, never whether the
  owner's camera is sending at that moment.
- **Off** shows the owner's photo or initials on `surfaceContainerHigh` with `videocam_off` where the owner's camera
  would be.
- **Another app holds the camera** when a video call starts or the camera is turned on: the call goes on with the
  camera off and a snackbar **"The camera is in use by another app"**.
- **The camera fails to start** for another reason: the call goes on with the camera off and a snackbar **"Couldn't
  turn on the camera"**.
- **Item 13's camera** (the phone's camera app) opened from a conversation during a video call: Android gives the
  camera to the app in front; ZapFast's camera stops, as for another app.

### The video call screen (slice A, F-CAL-6, F-CAL-5; DESIGN VideoCall)

The layout, colours, shapes and motion are DESIGN §11 VideoCall's; this spec lists only what it decides or leaves out.

- **The call window:** both call screens run in the call window, apart from ZapFast's main window, so ZapFast stays
  usable beside the PiP window and the return bar shows there (owner's yes, 2026-12-24, review item E7). Moving
  between the voice and video call screens stays in the call window. While a call is up, no other ZapFast screen
  enters PiP (the media viewer's PiP waits); the call keeps the window.
- **What each state shows:** this table is the one rule; every other section points to it. "Photo" means the person's
  photo or initials on `surfaceContainer`; for a locked chat it is item 25's lock icon in its place, always.

  | State | Screen | Big picture | Corner preview | Words |
  |---|---|---|---|---|
  | Placing or connecting a call placed with video | video | the owner's camera (or the owner's photo with `videocam_off` while it is off) | none | the state words |
  | Placing or connecting, answered with video but the owner's camera off | video | their photo | none | the state words |
  | Active, their camera on, no picture yet (up to 5 s) | video | the owner's camera, or the owner's photo with `videocam_off` | none | **"Connecting video…"** |
  | Active, asking to switch | video | the owner's camera | none | **"Asking {first name} to switch to video…"** |
  | Active, both cameras on | video | their picture | the owner's camera | the timer, "· HD" |
  | Active, only the owner's camera wanted on | video | their photo | the owner's camera | **"{first name}'s camera is off"** |
  | Active, only their camera on | video | their picture | the owner's photo with `videocam_off` | the timer, "· HD" |
  | Active, neither | voice | (item 25's layout) | none | item 25's |
  | Their picture stopped for 5 s while their camera is on | video | their last picture, dimmed | as before | **"Video paused"** |
  | Held | the screen it was on | their photo | the owner's photo with `videocam_off` | **"On hold"** |

  "Their camera" is what their phone says. A picture that has not arrived is never taken to mean their camera is off.
  The swap (below) changes only which of the two the big picture and the corner preview show.
- **Top scrim:** **minimize** (`keyboard_arrow_down`, spoken "Back to ZapFast"), the name cut with "…" on one line,
  and the state line: item 25's state words, then the timer, then **"· HD"** after the timer while their picture is
  720p or more on its short side (spoken "HD video"). The notes ("You're muted", the sound notes, and the words from
  the table) show under the state line, one at a time.
- **The corner preview** (108 × 152 dp, radius 24, DESIGN): top end by default.
  - **Drag** moves it; let go and it glides to the nearest of the four corners, clear of the top scrim and the control
    bar. The corner is kept for the rest of the call, on rotation too.
  - **Tap** swaps it with the big picture; tap again to swap back. The swap is undone when either camera goes off.
  - Spoken "Your camera"; TalkBack also offers the actions **Move to another corner** and **Swap pictures**.
- **The control bar** (DESIGN §6 "Call controls", translucent; icons only, each with a spoken label): **Mute** (item
  25's), **Camera** (`videocam`, active on `primaryContainer` when wanted on, spoken "Turn off camera"; off:
  `videocam_off`, spoken "Turn on camera"), **the route button** (item 25's), and the **End** pill (`call_end`,
  spoken "End call", wider, `error`).
- **Tap on the big picture** hides the top scrim, the control bar and the badge (the corner preview stays); another
  tap shows them. They hide by themselves after 5 seconds without a touch once their picture is showing, and show
  again on any note or state change. With TalkBack on they never hide.
- **Rotation:** the layout follows the phone (portrait and landscape); the call, the cameras and the swap carry on.
  The other person sees the owner's picture upright either way.
- **Reduced motion:** the corner preview moves to its corner without gliding, and the controls appear and hide
  without fading.

### From video to voice and back (slices A and C; intent question 4)

- **Which screen:** the state table above. The change between the two screens keeps the timer, mute and route, and
  needs no action.
- **On the voice call screen,** item 25's controls gain the **Camera** button (`videocam_off`, spoken "Switch to
  video") between Mute and the route button, as DESIGN VoiceCall draws it.
- **Asking to switch:** in a call where neither camera is on, the camera button turns the owner's camera wanted on
  (asking for the permission first, below) and asks the other person. Nothing from the owner's camera reaches them
  until they accept (fork point 7). The note goes when their picture arrives. The camera button (now "Turn off
  camera") withdraws the ask. If they have not switched after 60 seconds, the ask lapses: the owner's camera is no
  longer wanted on, the voice call screen comes back and reads **"{first name} didn't switch to video"** for 4
  seconds (spec question 2). Their accepting before the camera has turned off wins. If their app ends the ask
  earlier, the same note shows then. A withdrawn or lapsed ask returns the call to voice in the core too, so a later
  switch request from them shows (fork point 7).
- **Asking fails** (the core cannot ask): the call stays as it was, with a snackbar **"Couldn't switch to video"**.
- **A switch request:** when the other person turns their camera on in a call where the owner's is not wanted on,
  the voice call screen shows a card under the state line: **"{first name} wants to switch to video"** with
  **Switch** (filled) and **Not now** (text). **Switch** turns the owner's camera wanted on (permission first) and
  opens the video call screen with both pictures. **Not now** hides the card for this request and sends nothing
  (spec question 3); the camera button still answers the request while they keep asking. The card goes when they
  stop asking. Item 25's "Video calls aren't in ZapFast yet" note is removed.
- **Turning the camera off in a video call** keeps the call; their picture stays while their camera is on.

### The route and the screen (slice A; intent question 9)

- **Starting route:** a video call starts on a connected Bluetooth or wired headset if there is one, else the
  speaker, both when placed and when answered.
- **Changing to video** (the video call screen showing in an active call that was on the voice call screen) moves the
  route from the earpiece to the speaker, unless the owner picked the earpiece with the route button during this
  call. **Back to voice** (the voice call screen again) moves the speaker back to the earpiece only if ZapFast chose
  the speaker; a route the owner picked stays.
- **Android's call:** the call ZapFast reports to Android carries whether it is a video call, so cars, watches and
  Bluetooth show it as one (assumption: Android's own speaker choice for a video call never overrides these rules;
  the plan checks it on both phones).
- **The proximity sensor** is not used while the video call screen shows; item 25's at-the-ear rule applies again on
  the voice call screen when the route is the earpiece (item 14's proximity handling, shared with item 25).
- **The screen stays on** while the video call screen shows.

### Ringing and answering (slice B, F-CAL-3 for video)

- **A 1:1 video offer rings here** as item 25's voice calls do, on the same Incoming calls channel, over the lock
  screen, with the ringing notification and ringing screen, Decline, the quick replies, the locked-chat rule and the
  phone-only rules for a second call and for ringing turned off. The words change:
  - the ringing notification: **"Incoming video call"**;
  - the ringing screen's chip **"ZapFast · video call"**, and **"Incoming video call"** under the name; the Answer
    button shows `videocam` (spoken "Answer video call").
- **The phone-only notice is no longer shown for 1:1 video calls;** "Incoming video call · answer on your phone"
  stays only for the cases item 25 still sends to the phone (a call while another is up, ringing turned off here).
  Group video calls stay [item 31](../047-group-calls-and-tile/intent.md)'s.
- **No camera opens while ringing;** the ringing screen shows the photo as for voice.
- **Answer** asks for the microphone and the camera first if not granted, then answers with the camera wanted on and
  opens the video call screen with "Connecting…". With the camera refused, it answers with the camera off and shows
  the snackbar below; the screen follows the state table (a call offered with video stays a video call while their
  camera is on, since they chose video). With the microphone refused, the call keeps ringing, as item 25 says.
- **Answered over the lock screen,** the video call screen shows over the lock screen as item 25's call screen does;
  the camera works there, and leaving the screen shows the lock screen (assumption: Android shows the camera
  permission prompt over the lock screen on both phones; where it does not, the call is answered with the camera off
  and the snackbar, and the owner turns it on after unlocking).
- **The ongoing call notification** reads **"Ongoing video call"** while the video call screen would show, else item
  25's "Ongoing voice call".

### Picture-in-picture (slice D, F-CAL-6; intent question 5)

- **When:** Home, the back gesture or minimize, while the video call screen shows. Not from the voice call screen,
  the ringing screen, or with picture-in-picture turned off for ZapFast in Android's settings; then item 25's rules
  apply (the call goes on; the ongoing call notification, the status bar chip and the return bar bring it back).
- **The window** shows their picture only (or their photo while their camera is off; the lock icon for a locked
  chat), at the shape of their picture, with two buttons: **Mute** or **Unmute** and **End call**. A tap opens
  Android's PiP controls; the expand control brings back the video call screen.
- **The owner's camera keeps sending** while the window shows. **Closing the window** (Android's close or dragging it
  away) or **the screen turning off** stops sending and keeps the call; it sends again on going back to the call, as
  "The camera" says.
- **The return bar** inside ZapFast's main window shows as item 25 says while the PiP window is up; a tap brings the
  video call screen back.
- **The call ending** while in PiP closes the window, after item 25's end words show in it for 2 seconds.
- **A locked chat's call** in PiP shows "Locked chat" as its title where Android shows one; their live picture still
  shows (it is the call, not the chat).

### Heat and picture quality (slice E; intent question 6)

- **The cap,** by the phone's heat level (spec question 4 for how it is shown):

  | Heat level | Cap |
  |---|---|
  | none, light | 540p, 25 frames a second |
  | moderate | 480p, 25 frames a second |
  | severe | 480p, 15 frames a second |
  | critical or worse | the owner's camera off |

  Within the cap the core moves between steps as the network allows, as in the desktop build; its bitrate stays
  within the capped step's. At 15 frames a second the app hands over fewer frames. A lower heat level raises the cap
  again after the level has stayed lower for 30 seconds (so it does not flicker).
- **At critical,** the owner's camera is no longer wanted on and the screen showing reads **"The phone is too hot for
  video. Your camera is off."** for 6 seconds. The camera button at critical does not open the camera: it shows the
  same note and the camera stays off.
- **"HD"** is about their picture, not the owner's (above).
- **Raising the cap:** AC-17's measurement runs a 20-minute video call on each phone at 720p; if a phone stays below
  moderate, the build raises the none/light row to 720p for that phone, as a value kept for each of the two phones
  (no general per-model setting), and records it in `build.md`. The other rows stay.
- **No data saving setting** here; [item 28](../044-settings/intent.md) owns any call data setting.

### Mobile calls and hold (slice A; item 25's spec questions 1 and 7)

- **Item 25's hold,** built on mute, also stops the owner's camera sending while the mobile call lasts, and it sends
  again on resume if it is still wanted on and the call screen is on screen. Their picture is not shown while held:
  the state table's "Held" row.

### Permissions (slices A to C)

- **The camera,** new: asked at the first video call placed, answered or switched to, or at Switch on a request,
  together with the microphone when item 25 or [item 14](../029-voice-notes/spec.md) has not asked for it yet.
  Refused: the call goes on without the owner's camera (a voice call when placing, as above), with the snackbar
  **"Camera access is off. Turn it on in Settings"** and **"Settings"** (ZapFast's app settings). Refused for good
  (Android shows no prompt): the same snackbar, at each later video call.
- **The camera in the call service:** the camera runs only while the call screen or PiP window is on screen. The
  plan checks whether Android needs a `camera` foreground-service type for that; if it does, it is added only while
  ZapFast is on screen, never started from the background (assumption, beside item 25's for the microphone type).
- **Picture-in-picture** is declared on the call window; no runtime permission.
- **No change** to item 25's other permissions.

### Calls from locked chats (slice A; item 25's spec question 4)

- A video call from a locked chat rings, shows and is logged by item 25's locked-chat rule ("Locked chat" with the
  lock icon, out of the Calls list). On the video call screen and in PiP the name is "Locked chat" and the lock icon
  takes the place of every photo (the state table); the live pictures show, since they are the call.

### Accessibility (slices A to D)

- Every button reads its spoken label as listed. The pictures are not focusable except the corner preview, which
  reads as listed.
- TalkBack announces "Video started" when their picture first shows, "{first name}'s camera is off" and "{first name}
  turned on their camera" when it changes, the switch request card's words, and item 25's state words.
- Haptics (DESIGN §7): `TOGGLE` on Camera and on the switch-camera badge, `CONFIRM` on Switch, as item 25 for the
  rest.
- At 200 % text the top scrim's name takes two lines; the control bar stays icons only, with spoken labels.

### Bridge (module 10; part 1)

What a caller sees; the plan says how.

- **Commands, added to item 25's:**
  - place a call with video, with the owner's camera on or off;
  - answer with the camera on or off;
  - turn the owner's camera on and off (in a call with neither camera on, on asks to switch, or answers a switch
    request);
  - hand over one camera frame: its width, height, rotation and its YUV 4:2:0 planes as the camera gives them, with
    their strides (the exact layout is the plan's);
  - set the cap (the largest step).
- **The other person's picture:** a function that gives the latest picture the core decoded (width, height, rotation
  and the planes), or nothing if no new picture has come since the previous call of the function, which the app calls
  at most 30 times a second while a picture is on screen (TRD §7.10). It is kept per stream, with none naming the
  stream in a 1:1 call, so a later item can name one; the plan may fill a buffer the app reuses. Pictures never
  reach the app in events (TRD T-02).
- **Events, added to item 25's call update:** whether the call carries video, whether the owner's camera is wanted
  on, their camera as their phone says it is, and whether a switch request waits. Whether pictures are arriving,
  "Video paused" and "HD" come from the pictures themselves.
- **Not used on Android:** the core's camera list and camera choice commands; the app chooses the camera.
- **The fake core** does each of these, with a drawn moving test picture for their picture at each step size, their
  camera going off and on, switch requests made and withdrawn, an ask that is answered, withdrawn and lapsed,
  pictures that stop arriving, and the asking-failed and camera-failed errors.

### The fork change (module 10; part 1; intent question 1)

One fork pull request, rebased on item 25's two and going in after them. It touches the core's call, camera and
video files and the one rule item 25 adds for phone-only video offers; no other command list. In the desktop build
nothing changes. What the bridge's caller sees:

1. **On Android, the app is the core's camera:** the frames handed over are what the core's existing capture reads,
   at the size and rate the app hands them over; the core scales them to the step and lets surplus frames go as it
   does for a desktop camera. Camera on and off stays the existing camera command; frames stopping tells the other
   person nothing. Switching cameras uses the core's existing camera restart. The core opens no camera in the `core`
   build at any point (item 25's rule stands).
2. **Rotation:** frames come in the camera's own orientation with their rotation, worked out for the lens in use
   (the front camera's sensor is mirrored). The rotation goes to the other person as WhatsApp's own orientation field
   on each frame. Two assumptions, checked first by the plan:
   - the WhatsApp library the core uses (`whatsapp-rust`, a dependency outside the fork) can set that field on a
     sent frame; if it cannot, the plan names the dependency change, which would be a pull request outside the one
     fork pull request, and asks the owner;
   - WhatsApp's phone app honours the field as it does for a phone's own frames (AC-16).

   If either fails, the fallback is that the app turns frames upright before handing them over; each rotation then
   changes the picture's size, which costs a new encoder and a keyframe, and that is recorded.
3. **The cap:** the core keeps its three steps and its network rules and never steps above the largest step the app
   sets. The frame rate follows the frames handed over.
4. **Pictures for the bridge:** in the `core` build, their decoded picture reaches the bridge as YUV planes with its
   rotation, not turned or converted, and no picture of the owner's own camera is made.
5. **Starting with the camera off:** a call placed with video, a video offer answered, or a group call joined (for
   item 31), with the owner's camera off, works, and nothing is sent until the camera is turned on.
6. **Their camera apart from their pictures:** the call update carries their camera as their phone signals it,
   apart from whether pictures arrive.
7. **Asks:** a withdrawn or lapsed ask returns the call to voice, so a later switch request is seen; while an ask
   waits, nothing from the owner's camera is sent.
8. **Video offers ring here:** item 25's rule that sends a 1:1 video offer down the phone-only path is turned off, so
   a 1:1 video offer rings as a call; a video offer while another call is up, or with ringing turned off, still rings
   on the phone only.

## What will not change

- **Item 25's voice calls:** placing, ringing, answering, routes, the ear, quick replies, the Calls tab, missed calls,
  the phone-only notice for the cases it keeps, and their words.
- **The call rows in the conversation** and the "Missed video call" line on the chat list, as they stand.
- **Group video calls** and their tiles (F-CAL-9): item 31.
- **Screen sharing, effects, background blur, filters, call recording:** not offered.
- **Item 13's Camera button:** still opens the phone's camera app.
- **App lock and the privacy settings** (item 23, module 09): unchanged; this spec applies them as item 25 does.
- **Other people's data:** no picture of a call is stored, logged or sent anywhere but to the other person.

## Rules and edge cases

- **Two taps** on the video call button place one call; Switch and Not now pressed together: the first wins.
- **The other person's phone answers with their camera off:** the state table's "only the owner's camera" row.
- **Their picture stops arriving without their camera going off** (a poor network): the table's "Video paused" row;
  it clears when pictures arrive again.
- **The owner rotates the phone during a call:** the other person's picture of the owner stays upright.
- **A foldable or a split screen:** the video call screen fills its window; PiP is not entered from a split screen
  (Android's rule).
- **App lock** (item 23): the call screens and PiP show without unlocking; going from them to any other ZapFast
  screen asks for app lock.
- **`FLAG_SECURE`** (item 23) on another screen does not cover the call; the call screens set no `FLAG_SECURE`
  (assumption: no screenshot block on calls, matching WhatsApp).
- **Unlinked during a video call:** item 25's rule (the call ends, every screen and notification closes); the camera
  stops and the PiP window closes.
- **Logs:** each video action logs its kind, the step, the heat level and the outcome only: no picture, frame
  contents, JID, call id, name or number (PRD F-SEC-8); the bridge's scrubber masks the core's call ids as item 25's
  does. Fixtures and screenshots use DESIGN §12 sample data and drawn test pictures.

## Alternatives considered

- **The core keeps the camera on Android** (a native camera library in Rust): no seam, but CameraX already handles
  many makers' camera differences, rotation and lifecycle, which the core would have to redo (intent question 1; TRD
  T-12).
- **The core hands back full-colour pictures in events** (today's desktop path): no fork change for the remote side,
  but each frame is converted on the processor and copied across the bridge as a large event, which the TRD rules
  out (T-02, TR-4).
- **Show the owner's corner preview from the frames sent:** one camera use, but a delay and the core's conversion
  cost; CameraX shows the camera directly.
- **Turn the owner's frames upright on the phone** before handing them over: works with any receiver, but each
  rotation changes the picture's size, a new encoder and keyframe each time; kept as the fallback.
- **The phone's hardware encoder** (MediaCodec): less heat, but a second seam (encoded frames instead of raw ones),
  makers' encoder differences and WhatsApp compatibility to prove; TRD T-12 keeps it as the TR-3 fallback. AC-17
  showing 540p too hot would bring it back.
- **The core tells the app the size and rate to capture at:** less work per frame, but CameraX would restart on every
  network step; the app captures at the cap and the core scales within it.
- **Answer a video call with a "camera off" choice on the ringing screen:** the owner chose no extra choice (intent
  question 3).
- **PiP for voice calls too:** voice calls have nothing to show; the return bar does it (intent question 5).
- **PiP on ZapFast's main window** (TRD §7.10 today): no second window, but ZapFast could not be used beside the PiP
  window; the owner chose the call window (review item E7).
- **Keep 720p as the default cap:** the core's top step, but software encoding at 720p on the two phones risks heat
  during long calls; the owner chose 540p until the measurement (intent question 6).
- **Send a refusal on Not now:** the core has no command for it; a refusal would need another fork change
  (assumption: WhatsApp's own apps also let an unanswered request lapse; spec question 3).

## Risks and limits

- **A video call shows the owner's camera to a real person** and their picture to ZapFast. Hands-on runs only with the
  test contact chat named for the run, the person told first (AC-19); no picture of a real call is kept.
- **Heat and battery** from software encoding and decoding (the core's openh264). Encoding is limited by the cap and
  the heat steps; decoding their picture goes on at their size whatever the cap, also at critical (accepted; AC-17
  measures both). The 7-day soak ([item 30](../046-hardening/intent.md)) adds the long view.
- **Copying frames across the bridge** at 540p and 720p both ways (about 20 MB a second each way) is not yet measured;
  TRD TR-4 measured 640×480 at 24 frames a second. The plan's part 1 measures it at the cap sizes before part 2 starts
  (AC-22); if it is too slow, the seam's transport changes before any screen is built.
- **The camera seam is new code in the fork's call engine.** Checked by AC-18's tests and the desktop build's own
  tests.
- **The orientation field** may not be settable or honoured (above); the fallback turns frames upright on the phone.
- **Camera behaviour differs per phone maker** (sizes offered, front camera mirroring, the camera taken by another
  app); checked by hand on both phones (AC-16).
- **Picture-in-picture** can be turned off per app in Android's settings; then the call behaves as a voice call does
  when left (item 25's rules).
- **While the owner's camera is not sending** (PiP closed, screen off, hold), the other person's app may show the
  call as voice until it sends again.
- **The live picture of a locked chat's contact** shows on the call screens and in PiP; accepted, since it is the
  call.

## Acceptance criteria

| ID | When | Then | Checked by |
|---|---|---|---|
| AC-1 | Tap the video call button in a 1:1 conversation, contact info, New call, a Calls row of a video call and of a voice call, and of a call that turned into video; open a group and the "You" chat; a blocked chat; with a call up; not connected; two quick taps | The video call screen opens with the owner's camera and "Calling…"; the voice row places a voice call; the changed call's row shows `videocam`; no button for groups and the "You" chat; item 25's snackbars; one call placed | UI test on the fake core |
| AC-2 | Each row of the state table: placing, connecting, answered with the camera off, their camera on with no picture yet, asking, both on, only the owner's, only theirs, neither, pictures stopped for 5 s, held; a locked chat in each | The table's screen, big picture, corner and words; the lock icon in place of every photo for a locked chat; "Connecting video…" never shown as "camera is off" | View model tests on the fake core; screenshot tests light and dark |
| AC-3 | The video call screen with each state: muted, the sound notes, "· HD" at 720p and not at 540p, controls hidden and shown, after 5 s, with TalkBack on; 200 % text; right to left; landscape; reduced motion | DESIGN VideoCall's layout with these words; the controls hide and show as listed and never with TalkBack; no glide or fade with reduced motion | Screenshot tests light and dark, 200 % text, right to left, landscape; UI test |
| AC-4 | Drag the corner preview to each corner and let go mid-screen; rotate; tap it, tap again; a camera goes off while swapped; TalkBack's two actions | It snaps to the nearest corner clear of the scrim and bar, keeps its corner on rotation; the pictures swap and swap back; the swap undone; the actions work | UI test; screenshot tests |
| AC-5 | Switch camera; a phone with one camera; the front camera's view and the back camera's | The camera changes, the call goes on and the other person is not told the camera went off; no badge; front mirrored on the owner's screen only | UI test; hands-on on both phones |
| AC-6 | The camera button in a video call: off, on; another app holding the camera at the start and during the call; the camera failing; item 13's camera app opened mid-call; the screen off and on with the call screen over the lock screen and without it | Off shows the owner's photo with `videocam_off`, on restarts on the last camera; "The camera is in use by another app" or "Couldn't turn on the camera" and the call goes on; the camera sends again only when the call screen is on screen, never from the lock screen alone | View model test on the fake core; hands-on |
| AC-7 | Camera permission not granted, granted, refused, refused for good; at place, answer, ask to switch and Switch; microphone not yet asked too; the prompt at Answer over the lock screen | Asked together once; on refusal at place a voice call; at answer the call goes on with the camera off; "Camera access is off. Turn it on in Settings" and Settings; at each later video call for good | UI test on the fake core; hands-on |
| AC-8 | An incoming 1:1 video call, locked, screen off, ZapFast in front, another app in front; a video call while another call is up; with ringing turned off; from a locked chat | Rings with "Incoming video call", "ZapFast · video call" and the video Answer; no camera opens; the second and the ringing-off calls ring on the phone only with "Incoming video call · answer on your phone"; "Locked chat" with the lock icon | UI test of the ringing screen; view model test on the fake core; hands-on |
| AC-9 | Answer a video call: camera granted, refused, microphone refused; over the lock screen; leaving the screen there; the ongoing call notification in each | Camera on and the video call screen with "Connecting…"; camera off with the snackbar and the table's screens; still ringing; the screen over the lock screen and the lock screen after; "Ongoing video call" or "Ongoing voice call" as the screen | UI test on the fake core; hands-on |
| AC-10 | Ask to switch: answered, withdrawn with the camera button, not answered in 60 s, answered at 59 s, ended early by their app, asking failed; then a switch request after a withdrawn or lapsed ask; a switch request: Switch, Not now, withdrawn, answered with the camera button after Not now, Switch and Not now together; both cameras off in a video call | "Asking {first name} to switch to video…" then both pictures; nothing sent before they accept; back to voice; "{first name} didn't switch to video" and the camera off; the accept at 59 s wins; "Couldn't switch to video"; the later request's card shows; the card's words and buttons, gone when withdrawn; the first press wins; the voice call screen with the timer, mute and route kept | View model tests on the fake core; screenshot tests of the card and the voice screen's Camera button |
| AC-11 | Routes: a video call placed and answered with and without a headset; changing to video on the earpiece, and after the owner picked the earpiece; back to voice after each; proximity on each screen; Android's video state with Android's own speaker choice | Speaker or headset at start; speaker on change unless the owner picked the earpiece; back to the earpiece only when ZapFast chose the speaker; no proximity on the video call screen; Android's choice never overrides these | Unit test of the route rules; hands-on on both phones |
| AC-12 | Home, back and minimize in a video call; in a voice call; PiP turned off in Android's settings; Mute and End in the window; the expand control; ZapFast's main window and the return bar beside the window; the media viewer during a call; close the window; the screen off; going back by each way; the call ending in PiP; a locked chat in PiP | The window with their picture and two buttons, in the call window; voice calls use item 25's rules; Mute and End work; ZapFast usable beside it with the return bar; the media viewer enters no PiP; closing the window or the screen going off stops the camera sending; going back sends again if it is wanted on; the end words then the window closes; "Locked chat" and the lock icon | UI test; hands-on on both phones |
| AC-13 | The heat level: none, light, moderate, severe, critical, then lower for 10 s and for 30 s; the camera button at critical | The cap's table; 15 frames a second handed over at severe; raised only after 30 s; at critical the camera off with "The phone is too hot for video. Your camera is off.", and at the button the note with no camera opened | Unit test of the cap rules on a fake heat source; view model test |
| AC-14 | A mobile call during a video call, held and resumed, with the camera on and off before | The camera stops sending while held, the "Held" row; sends again on resume only if wanted on | View model test; hands-on |
| AC-15 | The bridge on sample data | Each command reaches the core; frames of each size, stride and rotation pass in; the latest picture returns with its size and rotation, nothing when nothing new, kept per stream; the cap reaches the core; the events carry their camera apart from pictures; `Debug` printing shows no picture contents, JID, call id, name or number | Rust unit tests in `zapfast-ffi` |
| AC-16 | Hands-on on the two phones: front and back camera, rotation both ways, switching camera, the other person's view on the primary phone and a second WhatsApp phone | The other person sees the owner upright and not mirrored, in every rotation and on both cameras; the orientation field honoured, or the fallback chosen and recorded | Hands-on checklist |
| AC-17 | A 20-minute video call on each phone at the 540p cap, then at 720p, each run twice | The heat levels, the time spent at each step, their picture's size, the frame rate, battery use, whether it was charging and the phone's system recorded; the none/light row raised to 720p for a phone that stays below moderate in both runs | Hands-on measurement, recorded in `build.md` |
| AC-18 | The fork change under the `desktop` feature and the `core` feature | Desktop tests pass unchanged; in `core`, no camera opened at any phase; frames from the seam are encoded and sent with their orientation; the cap is kept; frames stopping tells the other person nothing; a call placed, a video offer answered and a group call joined with the camera off, nothing sent until it is on; nothing sent while an ask waits; a lapsed or withdrawn ask returns to voice and a later request is seen; their camera carried apart from pictures; their picture reaches the bridge as YUV planes with its rotation; 1:1 video offers ring, and the phone-only cases stay | The fork's Rust tests |
| AC-19 | Hands-on on the owner's phone (intent question 10) | Only with the test contact chat, named for the run, the person told beforehand: place and answer a video call, both cameras, switch both ways, PiP, the heat note if reached; answered and declined elsewhere with the primary phone; no screenshot or recording of a real call; no other calls | Hands-on checklist |
| AC-20 | Logs during every video action | No picture or frame contents, JID, call id, name or number | Unit tests of `toString`s and the scrubber; logcat on the phone |
| AC-21 | TalkBack on the video call screen, the switch request card and PiP; haptics | Labels and announcements as listed; `TOGGLE` and `CONFIRM` as listed | TalkBack check on the phone; UI test |
| AC-22 | Frames copied across the bridge at 540p and 720p, 25 frames a second, both ways at once, on both phones (part 1, before part 2) | The time per frame and the memory use recorded; within TRD TR-4's budget, or the transport changed before part 2 | Benchmark on both phones, recorded in `build.md` |
| AC-23 | Split screen and a foldable; app lock over the call screens and PiP; a screenshot of a call screen; unlinked during a video call | The video call screen fills its window and no PiP from split screen; no unlock to see the call, an unlock to leave it; no screenshot block; the camera stops and the window closes | UI test; hands-on |

## Concerns

- **DESIGN VideoCall** draws the controls always showing and no camera-off, "Connecting video…" or "Video paused"
  states; this spec adds them, the switch request card, and the Camera button on VoiceCall (which DESIGN already
  draws and item 25 hid). **DESIGN IncomingCall** has a voice chip; this spec adds "ZapFast · video call" and the
  video Answer icon. DESIGN is the owner's document: the owner decides the DESIGN §11 change, which follows the
  owner's answers to intent questions 4, 5 and 7 (SDLC-GUIDE 7.18).
- **TRD §7.10** sets 480p at 15 to 24 frames a second, 360p at 12 frames a second at moderate heat, an `ImageAnalysis`
  target of 640×480 (which cannot feed a 540p step) and PiP on `MainActivity`. The owner chose 540p at 25 with the
  steps above (intent question 6; the core has no 360p step) and the call window (review item E7). TRD is the owner's
  document: the owner makes, or approves, the TRD §7.10 change.
- **PRD F-CAL-6** lists PiP "on home/back"; this spec adds minimize and keeps voice calls out of PiP (intent question
  5).
- **Item 25** (spec 040, accepted; plan part 1 in PR 112) owns the call service, the call screens, the channels and
  notifications, the return bar, the routes and the hold; this spec changes the words and rules listed and turns off
  its "until item 26" rules: the phone-only path for 1:1 video offers, the hidden video buttons and the "aren't in
  ZapFast yet" note. The call window moves item 25's call screen out of `MainActivity`, which item 25's part 2 plan
  (not yet written) takes up; item 25's documents are not edited here.
- **Item 14** (spec 029, module 04) owns the proximity handling shared with item 25; this spec only keeps it off on
  the video call screen.
- **Item 13** ([spec 028](../028-media-send/spec.md)) keeps the camera app intent; this item adds the first camera
  permission request.
- **Item 23** ([change 038](../038-privacy-and-security/spec.md)): locked-chat and app lock rules as item 25 applies
  them; no `FLAG_SECURE` on the call screens (assumption above).
- **Item 31** joins group calls with the camera off and builds on this item's camera, renderer and per-stream picture
  function; fork point 5 covers joining with the camera off, so item 31 needs no second fork change for it.
- **Items 29 and 30** use this item's heat numbers and include a video call in their audit and soak.
- **Core behaviour checked** against the fork's `android-core` branch at f3e6f0b (2026-12-24):
  - `Command::StartCall` carries a video flag; `SetCallCamera(bool)` turns the camera on and off and, in a voice
    call, calls `upgrade_to_video`, which answers a waiting switch request (`accept_video` with the peer's token) or
    asks the other person (`start_video`); there is no command to refuse a switch request (`src/backend.rs`,
    `src/calls.rs`);
  - `upgrade_to_video` sets the call's video flag and keeps it after the ask is withdrawn or lapses; a switch request
    is recorded only while that flag is off, so a later request is lost today (`src/calls.rs`,
    `src/backend/worker/calls.rs`);
  - `CallUpdate` carries `video`, `camera_on`, `remote_video` and `video_requested`; `remote_video` is set by the first
    decoded picture and cleared by their signalled inactive state, so it mixes the two; a switch request arrives as
    `PeerVideoStateChanged` with a token and is withdrawn by an inactive state (`src/calls.rs`);
  - pictures reach the screen as `VideoTick::Local` and `VideoTick::Remote` full-colour images through
    `Event::CallVideo`, with the peer's orientation turned during conversion (`src/calls.rs`, `src/backend.rs`);
  - the steps are 480p, 540p and 720p, all at 25 frames a second, moved by the network, each with a bitrate ceiling
    (`src/video_rate.rs`);
  - the capture loop scales frames to the step, lets surplus frames go before converting them, follows the rate
    frames arrive at, gets a new encoder on a new step, and restarts the camera on a device change (`src/calls.rs`);
  - the Android branch of `src/camera.rs` opens no camera ("Frames will come from the embedding app"); the video
    pipeline starts without a camera, so `require_video` does not refuse a video call for a missing camera;
  - own frames are built with no orientation set (the library's default, 0); whether the library can set it on send
    is not visible in the fork (`whatsapp-rust` is a separate dependency).

  The core has no thermal handling; the cap is new.
- **The fork change's order:** it touches `src/calls.rs`, `src/camera.rs` and the video pipeline, which item 25's
  engine pull request also touches, and the phone-only rule its command pull request adds; it is rebased on both and
  goes in after them, with no other command list touched.
- **Overlaps** (2026-12-24): step 3a owns the conversation's top bar where the video button goes; step 3b owns the
  Calls tab and the slot of the return bar; item 31 ([change 047](../047-group-calls-and-tile/intent.md)) builds
  group video on this item's renderer and camera; item 28 (change 044) may add a call data setting. None of their
  documents is edited here.

## Questions for the owner

1. **EGM review.** Run the EGM review on this spec before you accept it (installed for this session only)?
   Recommendation: run it, since a video call shows your camera to a real person and the fork's call engine changes.
   **Answer (owner, 2026-12-24):** yes.
2. **An ask nobody answers.** When you ask to switch to video and the other person doesn't switch within 60 seconds,
   turn your camera off, go back to the voice call and say "{first name} didn't switch to video"? Recommendation: yes,
   so your camera doesn't stay on unseen.
   **Answer (owner, 2026-12-24):** yes.
3. **Not now.** The core can't send a refusal, so Not now hides the card and sends nothing; the other person keeps
   waiting until they stop asking, as when you ignore a request in WhatsApp. Keep it that way, with no extra fork
   change? Recommendation: yes.
   **Answer (owner, 2026-12-24):** yes.
4. **The heat steps without a word.** Lower the picture quietly at moderate and severe heat, and say something only at
   critical, when your camera turns off? Recommendation: yes; the other person's picture is not affected and a note
   at each step would interrupt the call.
   **Answer (owner, 2026-12-24):** yes.

## Revisions

- 2026-12-24: written from the accepted intent.
- 2026-12-24: the owner's four answers recorded ("proceed with your recommended options for all of them"; yes
  to each, the EGM review included).
- 2026-12-24: the EGM review's fixes applied, every one on the owner's yes ("proceed with your recommended options for
  all of them", 2026-12-24), grouped as review items E1 to E22:
  - E1: one state table for the screens; "the call screens", "wanted on" and "their camera" defined; their camera
    carried apart from their pictures; "Connecting video…".
  - E2 to E4: the fork contract cut to what the core does not already do (the `require_video`, size-change and
    frames-stopping points dropped); a lapsed or withdrawn ask returns to voice; their picture kept per stream for
    the bridge.
  - E5: one rule for when the owner's camera sends; no camera opened from the background.
  - E6: one rotation model, with the library and the phone app as assumptions checked first.
  - E7: the call window (owner's yes; TRD §7.10 the owner's to change).
  - E8: the lock icon for locked chats; E9: the frame copy measured before part 2 (AC-22); E10: nothing sent before
    an ask is accepted; E11: the hold defined; E12: Concerns name the owner for DESIGN and TRD; E13: ACs for every
    rule (AC-12 split, AC-23 added); E14: module 04 added, 09 stated unchanged; E15 and E16: claims calibrated, the
    changed call's row; E17 to E22: decode heat, MediaCodec, AC-17's details, failure words, timing edges, call ids,
    Android's video state, wording.
  - Contested: the cap leaving the bitrate open (the step's ceiling holds it). Declined: the core telling the app what
    to capture, wording the seam for encoded frames, the heat forecast.
  - Added on the same yes, for item 31: a call can start (placed, answered, or a group call joined) with the owner's
    camera off (fork point 5).
- 2026-12-24: accepted by the owner ("proceed with your recommended options for all of them").
