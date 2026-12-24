# Spec: video calls

**Status:** Draft
**EGM review:** not run yet (spec question 1)
**Triage:** [TR-076](../../triage.md) · **Intent:** [intent.md](intent.md) · **Written:** 2026-12-24
**From:** [PRD §9.13](../../../PRD.md#913-calls-cal) F-CAL-6, and the video parts of F-CAL-2 and F-CAL-5;
[PRD §11.6](../../../PRD.md#116-calls); [TRD §7.10](../../../TRD.md#710-calls-f-cal-) "Video", T-02, T-12, T-14,
§4 (`CameraSource`), TR-4; [DESIGN](../../design/DESIGN.md) §6 "Call controls", §11 "VideoCall", "IncomingCall",
"Calls", `screens/VideoCall-*.png`; [spec 040](../040-voice-calls/spec.md) (item 25, accepted) ·
[build order](../../README.md#build-order) item 26
**Modules:** [06 Calls](../../system-review/06-calls.md),
[08 Notifications and system integration](../../system-review/08-notifications-and-system.md),
[03 Conversation and messaging](../../system-review/03-conversation-and-messaging.md),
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
picture's size follows the network and steps down when the phone gets warm. Everything item 25 decided for voice
(ringing, answer and decline, quick replies, locked chats, the Calls tab, missed calls, mobile calls) applies to video
calls unchanged, except where this spec says otherwise.

## Words used here

- **From [spec 040](../040-voice-calls/spec.md#words-used-here):** the owner, the core, the fork, the bridge, the
  fake core, the primary phone, this device, connected, a person's name and their first name, the test contact chat,
  the two phones, items and changes, running, a call, the live call, the call's phase, the outcome, the call log, an
  Android call, a mobile call, the route, the call screen (VoiceCall), the ringing screen, the quick replies, the
  ringing notification, the ongoing call notification, the phone-only notice, rings on the phone only, the return
  bar, a locked chat, design words, step 3a and step 3b.
- **A video call:** a call in which either camera is on, or that was placed or offered with video. **The video call
  screen** is DESIGN §11 VideoCall; **the voice call screen** is item 25's VoiceCall.
- **The owner's camera:** the phone's front or back camera, opened by ZapFast. **Their picture:** the other person's
  camera as it arrives. **The big picture** fills the screen; **the corner preview** is the small rounded one.
- **Picture-in-picture (PiP):** Android's small floating window that keeps showing a call while the owner uses
  something else.
- **The phone's heat level:** what Android reports as the phone's thermal status: none, light, moderate, severe,
  critical, emergency or shutdown.
- **A step:** one of the core's three picture sizes, 480p, 540p and 720p (the short side of the picture), each at
  25 frames a second, which the core moves between as the network allows. **The cap** is the largest step ZapFast
  lets the core use, and the frame rate it may send at.
- **Asking to switch:** the owner turning the camera on in a voice call, which asks the other person to switch to
  video. **A switch request:** the other person doing the same.
- **Spec question N** is a question in this spec's "Questions for the owner"; **intent question N** is one in
  [the intent](intent.md); **item 25's spec question N** is one in [spec 040](../040-voice-calls/spec.md).

## Decisions taken from the intent

- The app opens the camera (CameraX) and hands the core its frames; the core hands back the other person's picture
  as raw planes for the phone's GPU to draw. This is the item's one fork change, rebased on item 25's two (intent
  question 1).
- A video call button sits beside the voice call button on the conversation's top bar, in contact info and on each
  New call row; a Calls row calls back the way the call was made (intent question 2).
- Answer turns the camera on; no camera opens while the phone rings; no "answer with camera off" choice (intent
  question 3).
- In a voice call, the camera button asks to switch; a switch request shows **Switch** and **Not now**; with both
  cameras off the voice call screen shows (intent question 4).
- PiP for video calls only, with Mute and End, showing their picture only; the camera keeps sending in PiP and turns
  off when PiP is closed or the screen goes off (intent question 5).
- The cap is 540p at 25 frames a second; 480p at moderate heat; 480p at 15 frames a second at severe; the camera off
  with a note at critical. "HD" shows when their picture is 720p or more. The plan measures both phones and may raise
  the cap (intent question 6).
- The corner preview is draggable, snaps to corners, starts on the front camera, is mirrored for the front camera,
  and a tap swaps it with the big picture (intent question 7).
- The camera permission is asked at the first video call placed, answered or switched to; refused, the call goes on
  as voice with a snackbar (intent question 8).
- A video call starts on the speaker or a headset, keeps the screen on, does not use the proximity sensor while a
  camera is on, and follows the phone's rotation (intent question 9).
- Hands-on runs only with the test contact chat named for the run, the person told first; no picture of a real call
  is kept (intent question 10).

## Slices

The plan orders the build by its part 1 (bridge, camera, renderer, service and the fork change) and part 2 (screens);
within those, these slices say what can ship together, each working without the next. All need item 25 built and the
fork change.

- **Slice A, placing a video call:** the camera, the picture renderer, the video call screen, the corner preview,
  switch camera, camera on and off, the route and the screen rules, the camera permission, the video call buttons.
- **Slice B, ringing and answering:** video offers taken off the phone-only path, "Incoming video call" on the
  ringing notification and screen, Answer with the camera on.
- **Slice C, switching:** asking to switch, switch requests, Switch and Not now, back to the voice call screen.
- **Slice D, picture-in-picture.**
- **Slice E, heat:** the cap's steps by heat level, the critical note, the measurements that may raise the cap.

## What will change

### Placing a video call (slice A, F-CAL-2)

- **Where:** a video call button (`videocam`, spoken "Video call") beside the voice call button, after it: on the
  conversation's top bar of a 1:1 chat (step 3a's top bar), in contact info's action group as **Video** after
  **Voice** (item 21's slot), and on each row of New call. Groups, the "You" chat, broadcasts and channels have none,
  as for voice.
- **The Calls list:** each 1:1 row's button calls back the way that call was made: `call` for a voice call, `videocam`
  (spoken "Video call") for a video call. A call that changed from voice to video is logged as the core logs it.
- **Every rule item 25 states for the voice button holds:** one live call at a time ("You're already on a call"), a
  blocked person ("Unblock {first name} to call them"), not connected ("Connect to WhatsApp to make a call"), two quick
  taps place one call, the core's refusals mapped to those snackbars.
- **The permissions** are asked before placing (below). With the camera refused, a voice call is placed instead.
- **A tap** opens the video call screen at once with the owner's camera full screen, the name and **"Calling…"**,
  then **"Ringing…"**, then **"Connecting…"** once answered. When their picture arrives it takes the big picture and
  the owner's camera moves to the corner preview; until then the owner's camera stays full screen, also once the call
  is active (the timer shows).
- **End before it connects,** and how it ends: item 25's rules and end words, on the video call screen.

### The camera (slice A)

- **Starts on the front camera** in every call. The switch-camera badge on the corner preview (`cameraswitch`, spoken
  "Switch camera") moves between the front and back cameras; a phone with only one camera has no badge.
- **The owner's own view** of the front camera is mirrored, as a mirror is; the back camera is not. The other person
  always sees the picture the right way round.
- **The owner's camera is shown from the camera directly,** not from what the core sends, so the corner preview has
  no delay.
- **Camera on and off** (the camera button, below): off stops the camera, the core tells the other person, and the
  corner preview shows the owner's photo or initials on `surfaceContainerHigh` with `videocam_off`. On starts it again
  on the camera last used in this call.
- **The camera stops** when the call ends, when the screen turns off, when PiP is closed, when another app takes the
  camera, and at critical heat. It starts again by itself only where this spec says so (screen back on, return from a
  closed PiP); after another app took it, the owner turns it on again with the camera button.
- **Another app holds the camera** when a video call starts or the camera is turned on: the call goes on with the
  camera off and a snackbar **"The camera is in use by another app"**.
- **Item 13's camera** (the phone's camera app) opened from a conversation during a video call: Android gives the
  camera to the app in front; ZapFast's camera stops as above.

### The video call screen (slice A, F-CAL-6, F-CAL-5; DESIGN VideoCall)

The layout, colours, shapes and motion are DESIGN §11 VideoCall's; this spec lists only what it decides or leaves out.

- **The big picture:** their picture, filling the screen and cut to fit (never stretched); turned as they hold their
  phone. Before it arrives, or while their camera is off, the big picture is the owner's camera (before it arrives),
  or their photo or initials on `surfaceContainer` with **"{first name}'s camera is off"** (once the call is active
  and their camera stays off or goes off).
- **Top scrim:** **minimize** (`keyboard_arrow_down`, spoken "Back to ZapFast"), the name cut with "…" on one line,
  and the state line: item 25's state words, then the timer, then **"· HD"** after the timer while their picture is
  720p or more on its short side (spoken "HD video"). Item 25's notes ("You're muted", the two sound notes) show under
  the state line, one at a time.
- **The corner preview** (108 × 152 dp, radius 24, DESIGN): the owner's camera, top end by default.
  - **Drag** moves it; let go and it glides to the nearest of the four corners, clear of the top scrim and the control
    bar. The corner is kept for the rest of the call, on rotation too.
  - **Tap** swaps it with the big picture (their picture small, the owner's big); tap again to swap back. The swap
    is undone when either camera goes off.
  - Spoken "Your camera, drag to move, double tap to swap"; TalkBack also offers the actions **Move to another
    corner** and **Swap pictures**.
- **The control bar** (DESIGN §6 "Call controls", translucent): **Mute** (item 25's), **Camera** (`videocam`, active
  on `primaryContainer` when on, spoken "Turn off camera"; off: `videocam_off`, spoken "Turn on camera"), **the route
  button** (item 25's), and the **End** pill (`call_end`, spoken "End call", wider, `error`).
- **Tap on the big picture** hides the top scrim, the control bar and the badge (the corner preview stays); another
  tap shows them. They hide by themselves after 5 seconds without a touch once their picture is showing, and show
  again on any note, state change or TalkBack focus. With TalkBack on they never hide.
- **Rotation:** the layout follows the phone (portrait and landscape); the call, the cameras and the swap carry on.
  The other person sees the owner's picture upright either way.
- **Reduced motion:** the corner preview moves to its corner without gliding, and the controls appear and hide
  without fading.

### From video to voice and back (slices A and C; intent question 4)

- **Which screen:** the video call screen while either camera is on, or while a video call is still being placed or
  connecting; the voice call screen when both cameras are off in an active call. The change between them keeps the
  timer, mute and route, and needs no action.
- **On the voice call screen,** item 25's controls gain the **Camera** button (`videocam_off`, spoken "Switch to
  video") between Mute and the route button, as DESIGN VoiceCall draws it.
- **Asking to switch:** in a voice call, the camera button turns the owner's camera on (asking for the permission
  first, below) and the video call screen shows the owner's camera full screen with **"Asking {first name} to switch
  to video…"** under the state line. It goes when their picture arrives; the camera button (now "Turn off camera")
  withdraws the ask. If they have not switched after 60 seconds, the owner's camera turns off, the voice call screen
  comes back and reads **"{first name} didn't switch to video"** for 4 seconds (spec question 2).
- **A switch request:** when the other person turns their camera on in a voice call, the voice call screen shows a
  card under the state line: **"{first name} wants to switch to video"** with **Switch** (filled) and **Not now**
  (text). **Switch** turns the owner's camera on (permission first) and opens the video call screen with both
  pictures. **Not now** hides the card for this request and sends nothing (spec question 3); the camera button still
  answers the request while they keep asking. The card goes when they stop asking. Item 25's "Video calls aren't in
  ZapFast yet" note is removed.
- **Turning the camera off in a video call** keeps the call; their picture stays while their camera is on.

### The route and the screen (slice A; intent question 9)

- **Starting route:** a video call starts on a connected Bluetooth or wired headset if there is one, else the
  speaker, both when placed and when answered.
- **Changing to video** in a voice call moves the route from the earpiece to the speaker, unless the owner picked the
  earpiece with the route button during this call. **Back to voice** (both cameras off) moves the speaker back to the
  earpiece only if ZapFast chose the speaker; a route the owner picked stays.
- **The proximity sensor** is not used while either camera is on; item 25's at-the-ear rule applies again once both
  are off and the route is the earpiece.
- **The screen stays on** while the video call screen shows.

### Ringing and answering (slice B, F-CAL-3 for video)

- **A 1:1 video offer rings here** as item 25's voice calls do, on the same Incoming calls channel, over the lock
  screen, with the ringing notification and ringing screen, Decline, the quick replies, the locked-chat rule and the
  phone-only rules for a second call and for ringing turned off. The words change:
  - the ringing notification: **"Incoming video call"**;
  - the ringing screen's chip **"ZapFast · video call"**, and **"Incoming video call"** under the name; the Answer
    button shows `videocam` (spoken "Answer video call").
- **The phone-only notice for 1:1 video calls goes away;** "Incoming video call · answer on your phone" stays only for
  the cases item 25 still sends to the phone (a call while another is up, ringing turned off here). Group video calls
  stay item 31's.
- **No camera opens while ringing;** the ringing screen shows the photo as for voice.
- **Answer** asks for the microphone and the camera first if not granted, then answers with the camera on and opens
  the video call screen with "Connecting…". With the camera refused, it answers with the camera off and shows the
  snackbar below; the call shows the voice call screen until their picture arrives, then the video call screen with
  the owner's corner preview showing the camera off. With the microphone refused, item 25's rule: still ringing.
- **Answered over the lock screen,** the video call screen shows over the lock screen as item 25's call screen does;
  the camera works there, and leaving the screen shows the lock screen.
- **The ongoing call notification** reads **"Ongoing video call"** while either camera is on, else item 25's
  "Ongoing voice call".

### Picture-in-picture (slice D, F-CAL-6; intent question 5)

- **When:** Home, the back gesture or minimize, while the video call screen shows. Not from the voice call screen,
  the ringing screen, or with picture-in-picture turned off for ZapFast in Android's settings; then item 25's rules
  apply (the call goes on, the ongoing call notification, the chip and the return bar bring it back).
- **The window** shows their picture only (or their photo or initials while their camera is off), at the shape of
  their picture, with two buttons: **Mute** or **Unmute** and **End call**. A tap opens Android's PiP controls; the
  expand control brings back the video call screen.
- **The owner's camera keeps sending** while the window shows. **Closing the window** (Android's close or dragging it
  away) turns the owner's camera off and keeps the call; going back to the call (notification, chip, return bar)
  turns it on again if it was on before. **The screen turning off** does the same.
- **The return bar** inside ZapFast shows as item 25 says, on every screen but the call screens, also while the PiP
  window is up.
- **The call ending** while in PiP closes the window, after item 25's end words show in it for 2 seconds.
- **A locked chat's call** in PiP shows "Locked chat" as its title where Android shows one; their picture still
  shows (it is the call, not the chat).

### Heat and picture quality (slice E; intent question 6)

- **The cap,** by the phone's heat level (spec question 4 for how it is shown):

  | Heat level | Cap |
  |---|---|
  | none, light | 540p, 25 frames a second |
  | moderate | 480p, 25 frames a second |
  | severe | 480p, 15 frames a second |
  | critical or worse | the owner's camera off |

  Within the cap the core moves between steps as the network allows, as on desktop. A lower heat level raises the cap
  again after the level has stayed lower for 30 seconds (so it does not flicker); the camera stays off after critical
  until the owner turns it on.
- **At critical,** the owner's camera turns off and the call screen reads **"The phone is too hot for video. Your
  camera is off."** for 6 seconds. The camera button can turn it on again; at critical it turns off again with the
  same note.
- **"HD"** is about their picture, not the owner's (above).
- **Raising the cap:** the plan's measurement (AC-17) runs a 20-minute video call on each phone at 720p; if a phone
  stays below moderate, the plan raises the cap to 720p for that phone model and records it. This spec's behaviour
  does not change otherwise.
- **No data saving setting** here; item 28 owns any call data setting.

### Mobile calls and hold (slice A; item 25's spec questions 1 and 7)

- **The hold** item 25 builds on mute also turns the owner's camera off while the mobile call lasts, and turns it on
  again on resume if it was on. Their picture is not shown while held (the video call screen shows "On hold" over
  their photo).

### Permissions

- **The camera,** new: asked at the first video call placed, answered or switched to, or at Switch on a request,
  together with the microphone when item 25 or item 14 has not asked for it yet. Refused: the call goes on as voice,
  with the snackbar **"Camera access is off. Turn it on in Settings"** and **"Settings"** (ZapFast's app settings).
  Refused for good (Android shows no prompt): the same snackbar, at each later video call.
- **A `camera` foreground-service type** joins item 25's `phoneCall` and `microphone` while the owner's camera is on.
- **Picture-in-picture** is declared on the call's screen; no runtime permission.
- **No change** to item 25's other permissions.

### Calls from locked chats (item 25's spec question 4)

- A video call from a locked chat rings, shows and is logged by item 25's locked-chat rule ("Locked chat" with the
  lock icon, out of the Calls list). The video call screen shows "Locked chat" as the name; the pictures show.

### Accessibility

- Every button reads its spoken label as listed. The pictures are not focusable except the corner preview, which
  reads as listed.
- TalkBack announces "Video started" when their picture first shows, "{first name}'s camera is off" and "{first name}
  turned on their camera" when it changes, the switch request card's words, and item 25's state words.
- With TalkBack on, the controls never hide.
- Haptics (DESIGN §7): `TOGGLE` on Camera and on the switch-camera badge, `CONFIRM` on Switch, as item 25 for the
  rest.
- At 200 % text the top scrim's name takes two lines and the control bar's labels stay as icons with spoken labels.

### Bridge (module 10)

What a caller sees; the plan says how.

- **Commands, added to item 25's:** place a call with video; turn the owner's camera on and off (in a voice call this
  asks to switch, or answers a switch request); hand over one camera frame (its width, height, rotation and the
  three planes of a YUV 4:2:0 picture, the I420 layout); set the cap (the largest step and the frame rate); answer
  with the camera on or off.
- **The other person's picture:** a function that returns the latest picture the core decoded (width, height,
  rotation and the three planes), or none since the last call, which the app calls at most 30 times a second while a
  picture is on screen (TRD §7.10). Pictures never travel in events (TRD T-02).
- **Events, added to item 25's call update:** whether the call carries video, whether the owner's camera is on,
  whether their picture is arriving, whether a switch request waits, and the size of their picture (for "HD").
- **Not used on Android:** the core's camera list and camera choice commands; the app chooses the camera.
- **The fake core** does each of these, with a drawn moving test picture for their picture at each step size, their
  camera going off and on, switch requests made and withdrawn, an ask that is answered and one that is not, and
  pictures that stop arriving.

### The fork change (module 10; intent question 1)

One fork pull request, rebased on item 25's two and going in after them. It touches the core's call, camera and
video files and the one switch item 25 adds for phone-only video offers; no other command list.

1. **The camera seam** (`CameraSource`, TRD §4). Its contract:
   - in the `core` build the core opens no camera at any point (item 25's rule stands); its video pipeline takes the
     app's frames instead of a camera's, as I420 with a rotation, at whatever rate the app hands them over;
   - a frame's size may change between frames (switching camera, rotation); the core starts a new encoder and sends a
     keyframe, as it does on desktop for a new size;
   - the rotation goes to the other person as WhatsApp's own orientation field on each frame, so the picture is not
     turned on the phone's processor (assumption: WhatsApp's phone app honours it as it does for a phone's own
     frames; the plan checks it on the primary phone and, if not, turns the frames upright before handing them over);
   - the cap: the core keeps its three steps and its network rules, never goes above the largest step the app sets,
     and sends no faster than the frame rate the app sets;
   - frames stop arriving (camera off, PiP closed): the other person is told the camera is off, as `SetCallCamera`
     off does today, and no frozen picture is sent;
   - answering a video offer with the camera off, and placing a call with video before the first frame, are allowed:
     the pipeline is installed and waits for frames (`require_video` no longer fails in the `core` build for a
     missing camera; it still fails if the encoder cannot start);
   - the corner preview's own picture (`VideoTick::Local`) is not made in the `core` build.
   Desktop behaviour is unchanged.
2. **Their picture as raw planes:** in the `core` build the decoded picture is kept as I420 with its rotation, the
   latest one only, for the bridge's function (above), instead of a full-colour image in an event; it is not turned
   or converted.
3. **Video offers ring here:** item 25's switch that sends a 1:1 video offer down the phone-only path is turned off,
   so a 1:1 video offer rings as a call; a video offer while another call is up, or with ringing turned off, still
   rings on the phone only.

## What will not change

- **Item 25's voice calls:** placing, ringing, answering, routes, the ear, quick replies, the Calls tab, missed calls,
  the phone-only notice for the cases it keeps, and their words.
- **The call rows in the conversation** and the "Missed video call" line on the chat list, as items 7 and 9 built
  them.
- **Group video calls** and their tiles (F-CAL-9): item 31.
- **Screen sharing, effects, background blur, filters, call recording:** not offered.
- **Item 13's Camera button:** still opens the phone's camera app.
- **Other people's data:** no picture of a call is stored, logged, saved or sent anywhere but to the other person.

## Rules and edge cases

- **Two taps** on the video call button place one call; Switch and Not now together: the first wins.
- **The other person's phone answers with their camera off:** the call is active, the big picture shows their photo
  with "{first name}'s camera is off", the owner's camera stays in the big picture until theirs arrives.
- **Both cameras off for a moment while switching camera:** not a change to voice; switching keeps the camera on.
- **Their picture stops arriving without their camera going off** (a poor network): the last picture stays; after
  5 seconds with none, it dims and reads **"Video paused"**; it clears when pictures arrive again.
- **The owner rotates the phone during a call:** the other person's picture of the owner stays upright.
- **A foldable or a split screen:** the video call screen fills its window; PiP is not entered from a split screen
  (Android's rule).
- **App lock** (item 23): the video call screen and PiP show without unlocking; going from them to any other ZapFast
  screen asks for app lock.
- **`FLAG_SECURE`** (item 23) on another screen does not cover the call; the call screens set no `FLAG_SECURE`
  (assumption: no screenshot block on calls, matching WhatsApp).
- **Unlinked during a video call:** item 25's rule (the call ends, every screen and notification closes); the camera
  stops and the PiP window closes.
- **Logs:** each video action logs its kind, the step, the heat level and the outcome only: no picture, frame
  contents, id, name or number (PRD F-SEC-8). Fixtures and screenshots use DESIGN §12 sample data and drawn test
  pictures.

## Alternatives considered

- **The core keeps the camera on Android** (a native camera library in Rust): no seam, but CameraX handles every
  phone maker's camera quirks, rotation and lifecycle, which the core would have to redo (intent question 1; TRD
  T-12).
- **The core hands back full-colour pictures in events** (today's desktop path): no fork change for the remote side,
  but each frame is converted on the processor and copied across the bridge as a large event, which the TRD rules
  out (T-02, TR-4).
- **Show the owner's corner preview from the frames sent:** one camera use, but a delay and the core's conversion
  cost; CameraX shows the camera directly.
- **Turn the owner's frames upright on the phone** before handing them over: works with any receiver, but costs a
  processor copy per frame; kept as the fallback if WhatsApp ignores the orientation field.
- **Answer a video call with a "camera off" choice on the ringing screen:** the owner chose no extra choice (intent
  question 3).
- **PiP for voice calls too:** voice calls have nothing to show; the return bar does it (intent question 5).
- **Keep 720p as the default cap:** the core's top step, but software encoding at 720p on the two phones risks heat
  during long calls; the owner chose 540p until the measurement (intent question 6).
- **Send a refusal on Not now:** the core has no command for it; a refusal would need another fork change, and
  WhatsApp's own apps let a request lapse (spec question 3).

## Risks and limits

- **A video call shows the owner's camera to a real person** and their picture to ZapFast. Hands-on runs only with the
  test contact chat named for the run, the person told first (AC-19); no picture of a real call is kept.
- **Heat and battery** from software encoding (the core's openh264). Limited by the cap, the heat steps and AC-17's
  measurement; the 7-day soak (item 30) adds the long view.
- **The camera seam is new code in the fork's call engine.** Limited by its stated contract, desktop unchanged
  (upstream tests under the `desktop` feature) and AC-18.
- **The orientation field** may not be honoured by every WhatsApp client; the fallback turns frames upright on the
  phone (above).
- **Camera behaviour differs per phone maker** (sizes offered, front camera mirroring, the camera taken by another
  app); checked by hand on both phones (AC-16).
- **Picture-in-picture** can be turned off per app in Android's settings; then the call behaves as a voice call does
  when left (item 25's rules).
- **An ask nobody answers** turns off after 60 seconds (spec question 2); WhatsApp's own timeout may differ.

## Acceptance criteria

| ID | When | Then | Checked by |
|---|---|---|---|
| AC-1 | Tap the video call button in a 1:1 conversation, contact info, New call, a Calls row of a video call and of a voice call; in a group, the "You" chat, a blocked chat; with a call up; not connected; two quick taps | The video call screen opens with the owner's camera and "Calling…"; the voice row places a voice call; no button for groups and the "You" chat; item 25's snackbars; one call placed | UI test on the fake core |
| AC-2 | Each phase of a placed video call; their picture arriving; their camera off at answer, off and on during the call; pictures stopping for 5 s | The state words; the owner's camera full screen until their picture arrives, then the corner; "{first name}'s camera is off" with their photo; "Video paused" dimmed, cleared when pictures return | View model tests on the fake core; screenshot tests light and dark |
| AC-3 | The video call screen with each state: muted, the sound notes, "· HD" at 720p and not at 540p, controls hidden and shown, after 5 s, with TalkBack on; 200 % text; right to left; landscape | DESIGN VideoCall's layout with these words; the controls hide and show as listed and never with TalkBack | Screenshot tests light and dark, 200 % text, right to left, landscape |
| AC-4 | Drag the corner preview to each corner and let go mid-screen; rotate; tap it, tap again; a camera goes off while swapped; TalkBack's two actions | It snaps to the nearest corner clear of the scrim and bar, keeps its corner on rotation; the pictures swap and swap back; the swap undone; the actions work | UI test; screenshot tests |
| AC-5 | Switch camera; a phone with one camera; the front camera's view and the back camera's | The camera changes and the call goes on; no badge; front mirrored on the owner's screen only | UI test; hands-on on both phones |
| AC-6 | The camera button in a video call: off, on; another app holding the camera at the start and during the call; item 13's camera app opened mid-call | Off stops the camera and shows the owner's photo with `videocam_off`, on restarts it on the last camera; "The camera is in use by another app" and the call goes on | View model test on the fake core; hands-on |
| AC-7 | Camera permission not granted, granted, refused, refused for good; at place, answer, ask to switch and Switch; microphone not yet asked too | Asked together once; on refusal a voice call goes on with "Camera access is off. Turn it on in Settings" and Settings; at each later video call for good | UI test on the fake core |
| AC-8 | An incoming 1:1 video call, locked, screen off, ZapFast in front, another app in front; a video call while another call is up; with ringing turned off; from a locked chat | Rings with "Incoming video call", "ZapFast · video call" and the video Answer; no camera opens; the second and the ringing-off calls ring on the phone only with "Incoming video call · answer on your phone"; "Locked chat" | UI test of the ringing screen; view model test on the fake core; hands-on |
| AC-9 | Answer a video call: camera granted, refused, microphone refused; over the lock screen; leaving the screen there | Camera on and the video call screen with "Connecting…"; camera off with the snackbar, voice screen until their picture arrives; still ringing; the screen over the lock screen and the lock screen after | UI test on the fake core; hands-on |
| AC-10 | Ask to switch in a voice call: answered, withdrawn with the camera button, not answered in 60 s; a switch request: Switch, Not now, withdrawn, answered with the camera button after Not now; both cameras off in a video call | "Asking {first name} to switch to video…" then both pictures; back to voice; "{first name} didn't switch to video" and the camera off; the card's words and buttons, gone when withdrawn; the voice call screen with the timer, mute and route kept | View model tests on the fake core; screenshot tests of the card and the voice screen's Camera button |
| AC-11 | Routes: a video call placed and answered with and without a headset; changing to video on the earpiece, and after the owner picked the earpiece; back to voice after each; proximity while a camera is on and after | Speaker or headset at start; speaker on change unless the owner picked the earpiece; back to the earpiece only when ZapFast chose the speaker; no proximity while a camera is on | Unit test of the route rules; hands-on on both phones |
| AC-12 | Home, back and minimize in a video call; in a voice call; PiP turned off in Android's settings; Mute and End in the window; the expand control; close the window; the screen off and on; the call ending in PiP | The window with their picture and two buttons; voice calls use item 25's rules; Mute and End work; the screen comes back; the camera off when closed or the screen off and on again on return; the end words then the window closes | UI test; hands-on on both phones |
| AC-13 | The heat level: none, light, moderate, severe, critical, then lower for 10 s and for 30 s; the camera turned on at critical | The cap's table; raised only after 30 s; at critical the camera off with "The phone is too hot for video. Your camera is off.", and off again with the note | Unit test of the cap rules on a fake heat source; view model test |
| AC-14 | A mobile call during a video call, held and resumed, with the camera on and off before | The camera off while held, "On hold" over their photo; on again on resume only if it was on | View model test; hands-on |
| AC-15 | The bridge on sample data | Each command reaches the core; frames of each size and rotation pass in; the latest picture returns with its size and rotation, none when nothing new; the cap reaches the core; `Debug` printing shows no picture contents, id, name or number | Rust unit tests in `zapfast-ffi` |
| AC-16 | Hands-on on the two phones: front and back camera, rotation both ways, switching camera, the other person's view on the primary phone and a second WhatsApp phone | The other person sees the owner upright and not mirrored, in every rotation and on both cameras; the orientation field honoured, or the fallback chosen and recorded | Hands-on checklist |
| AC-17 | A 20-minute video call on each phone at the 540p cap, then at 720p | The heat levels, frame rate and battery use recorded; the cap raised to 720p for a phone that stays below moderate | Hands-on measurement, recorded in `build.md` |
| AC-18 | The fork change under the `desktop` feature and the `core` feature | Desktop tests pass unchanged; in `core`, no camera opened at any phase; frames from the seam are encoded and sent with their orientation; a size change starts a new encoder with a keyframe; the cap is kept; frames stopping tells the peer the camera is off; a video offer answered with the camera off and placed before the first frame; their picture kept as I420 with its rotation; 1:1 video offers ring, and the phone-only cases stay | The fork's Rust tests |
| AC-19 | Hands-on on the owner's phone (intent question 10) | Only with the test contact chat, named for the run, the person told beforehand: place and answer a video call, both cameras, switch both ways, PiP, the heat note if reached; answered and declined elsewhere with the primary phone; no screenshot or recording of a real call; no other calls | Hands-on checklist |
| AC-20 | Logs during every video action | No picture or frame contents, id, name or number | Unit tests of `toString`s and the scrubber; logcat on the phone |
| AC-21 | TalkBack on the video call screen, the switch request card and PiP; haptics | Labels and announcements as listed; `TOGGLE` and `CONFIRM` as listed | TalkBack check on the phone; UI test |

## Concerns

- **DESIGN VideoCall** draws the controls always showing and no camera-off or "Video paused" states; this spec adds
  them, the switch request card, and the Camera button on VoiceCall (which DESIGN already draws and item 25 hid).
  **DESIGN IncomingCall** has a voice chip; this spec adds "ZapFast · video call" and the video Answer icon. The plan
  updates DESIGN §11's lines to match.
- **TRD §7.10** sets 480p at 15 to 24 frames a second and 360p at 12 frames a second at moderate heat; the owner chose
  540p at 25 with the steps above (intent question 6), and the core has no 360p step. TRD §7.10 puts PiP on
  `MainActivity`; the plan places it where item 25's call screen lives. The plan updates TRD §7.10.
- **PRD F-CAL-6** lists PiP "on home/back"; this spec adds minimize and keeps voice calls out of PiP (intent question
  5).
- **Item 25** (spec 040, accepted; plan part 1 in PR 112) owns the call service, the call screens, the channels and
  notifications, the return bar, the routes and the hold; this spec changes the words and rules listed and turns off
  its "until item 26" rules: the phone-only path for 1:1 video offers, the hidden video buttons and the "aren't in
  ZapFast yet" note.
- **Item 14** (spec 029) owns the proximity handling shared with item 25; this spec only turns it off while a camera
  is on.
- **Item 13** (spec 028) keeps the camera app intent; this item adds the first camera permission request.
- **Item 23** (change 038): locked-chat and app lock rules as item 25 applies them; no `FLAG_SECURE` on the call
  screens (assumption above).
- **Items 29 and 30** use this item's heat numbers and include a video call in their audit and soak.
- **Core behaviour checked** against the fork's `android-core` branch at f3e6f0b (2026-12-24):
  - `Command::StartCall` carries a video flag; `SetCallCamera(bool)` turns the camera on and off and, in a voice
    call, calls `upgrade_to_video`, which answers a waiting switch request (`accept_video` with the peer's token) or
    asks the other person (`start_video`); there is no command to refuse a switch request (`src/backend.rs`,
    `src/calls.rs`);
  - `CallUpdate` carries `video`, `camera_on`, `remote_video` and `video_requested`; a switch request arrives as
    `PeerVideoStateChanged` with a token and is withdrawn by an inactive state (`src/calls.rs`);
  - pictures reach the screen as `VideoTick::Local` and `VideoTick::Remote` full-colour images through
    `Event::CallVideo`, with the peer's orientation turned during conversion (`src/calls.rs`, `src/backend.rs`);
  - the steps are 480p, 540p and 720p, all at 25 frames a second, moved by the network (`src/video_rate.rs`);
  - a new picture size gets a new encoder (`src/calls.rs`);
  - the Android branch of `src/camera.rs` opens no camera ("Frames will come from the embedding app"), and
    `require_video` refuses a video call with no video pipeline;
  - own frames are sent with orientation 0 today.
  The core has no thermal handling and no frame rate cap below 25; the seam adds the cap.
- **The fork change's order:** it touches `src/calls.rs`, `src/camera.rs` and the video pipeline, which item 25's
  engine pull request also touches, and the phone-only switch its command pull request adds; it is rebased on both and
  goes in after them, with no other command list touched.
- **Overlaps** (2026-12-24): step 3a owns the conversation's top bar where the video button goes; step 3b owns the
  Calls tab; item 31 (change 047) builds group video on this item's renderer and camera; item 28 (change 044) may add
  a call data setting. None of their documents is edited here.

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
