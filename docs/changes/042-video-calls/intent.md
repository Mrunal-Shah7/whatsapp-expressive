# Intent: video calls

**Status:** Accepted (owner, 2026-12-24)
**Triage:** [TR-076](../../triage.md) · **Raised by:** Owner · **Written:** 2026-12-24 by Claude, with the owner
**From:** [PRD §9.13](../../../PRD.md#913-calls-cal) F-CAL-6, and the video parts of F-CAL-2 and F-CAL-5;
[PRD §11.6](../../../PRD.md#116-calls); [TRD §7.10](../../../TRD.md#710-calls-f-cal-) "Video", T-12, T-14, §4 (the
camera seam), §4.2, TR-4; DESIGN §6 "Call controls", §11 "VideoCall", "IncomingCall", "Calls",
`screens/VideoCall-*.png`; [change 040](../040-voice-calls/spec.md) (item 25's spec, accepted)
**Build order:** 26

<!-- Status becomes: Accepted (owner, YYYY-MM-DD) | Rejected (owner, date): reason | Superseded by change NNN.
     Why and for whom. No solution design, no file names. -->

## Problem

Once item 25 is built, ZapFast places, rings for and answers 1:1 voice calls, but nothing with a picture. By the
owner's choice (item 25, spec question 9), an incoming video call rings on the primary phone only, with the quiet
notice "Incoming video call · answer on your phone"; no video call button is offered anywhere; a past video call's
call button calls back with voice; and when the other person turns their camera on during a voice call, ZapFast only
says "{first name} wants to switch to video. Video calls aren't in ZapFast yet." So for every video call the owner
still has to pick up the primary phone.

The core already has the WhatsApp side of video in a 1:1 call: placing a call with video (`StartCall` with video on),
answering a video offer, turning the camera on and off (`SetCallCamera`), turning a voice call into a video call and
answering the other person's request to do so, and the camera's frame rate and picture size adapted to the network
(three steps, 480p, 540p and 720p, all at 25 frames a second, moved by what the other side reports receiving). It
encodes and decodes the picture itself with `openh264`, and reports the peer's picture as it arrives. What it does not
have on Android is a camera: its Android branch opens none ("frames will come from the embedding app"), so a video
call has nothing to send, and answering a video offer without a camera is refused. It also hands out both pictures
as full-colour desktop images through events, where the TRD wants the raw picture handed over through a dedicated
function (T-02, TR-4) and drawn by the phone's GPU (T-12). The TRD decided that on Android the app owns the camera
(CameraX) and gives the core its frames, through a seam the fork does not have yet (TRD §4, "`CameraSource` with item
26").

The PRD's words:

> **F-CAL-6** (P0): Video calls: full-screen remote video, a draggable local preview (rounded square, snaps to
> corners), camera switch, and Picture-in-Picture on home/back.
>
> **F-CAL-2** (P0): Place 1:1 **voice** and **video** calls from the conversation, the call log or contact info
> (core `StartCall`).
>
> **F-CAL-5** (P0): In-call screen (M3E): […] A ButtonGroup of controls: mute, speaker/route picker, video toggle,
> flip camera, end (a large red pill).

Group calls, with or without video (F-CAL-9), are item 31.

## Proposed outcome

- **Placing a video call.** A video call button beside item 25's voice call button: on the conversation's top bar (1:1
  chats), in contact info and on each row of the New call picker. A Calls row's call button calls back the way the call
  was made, video for a video call. The call screen opens at once on the owner's own camera, full screen, with
  "Calling…" and then "Ringing"; when the other person answers, their picture takes the screen and the owner's moves
  to the corner.
- **Ringing.** An incoming video call rings as item 25's voice calls do (call notification, lock screen, ringing
  screen inside ZapFast), saying "Incoming video call", with Answer and Decline and the quick replies. The phone-only
  notice for video calls goes away.
- **In the call.** DESIGN's VideoCall screen: the other person's picture full screen; a top scrim with the name, the
  timer and "HD" when their picture arrives at high definition; the owner's own picture in a rounded corner preview
  that can be dragged and snaps to the nearest corner, with a switch-camera badge (front and back); and the translucent
  control bar: mute, camera on and off, the route, and End. Tapping the picture hides and shows the controls. The
  call starts on the speaker, as a video call should, and the proximity sensor is not used while a camera is on.
- **Turning a call into video and back.** In a voice call, the camera button (hidden until now) asks the other person
  to switch to video. When they ask, ZapFast says so and offers to switch. With both cameras off, the call shows item
  25's voice call screen; when either camera is on, the video screen.
- **Leaving the screen.** Home, back or the minimize button during a video call shrinks it into a picture-in-picture
  window with Mute and End, and tapping the window brings the call back. Voice calls keep item 25's return bar and
  ongoing notification.
- **Heat and data.** The picture's size and frame rate follow the network, as the core does on desktop, and step down
  when the phone gets warm, so a long call does not overheat the phone or stutter.

The owner would notice it the first time a video call from someone rings on the second phone and they see that person
there.

## Affected users and systems

- **Users:** the owner, on the OnePlus Nord CE 4 and the Moto, and the people they video call, who see the owner's
  camera.
- **Modules:** [06 Calls](../../system-review/06-calls.md) (the video call screen, the corner preview, picture-in-
  picture, the camera and picture pumps, heat handling, the video parts of the call service and Telecom),
  [08 Notifications and system integration](../../system-review/08-notifications-and-system.md) (the call
  notifications' video wording, the camera foreground-service type, picture-in-picture),
  [03 Conversation and messaging](../../system-review/03-conversation-and-messaging.md) (the video button on the top
  bar), [05 Chat info, groups and contacts](../../system-review/05-chat-info-groups-and-contacts.md) (the video button
  in contact info and the New call picker), [02 Chat list and organization](../../system-review/02-chat-list-and-organization.md)
  (the Calls row's button), [10 Platform](../../system-review/10-platform.md) (the bridge's camera and picture
  functions, the fork change, the camera permission).
- **Outside systems:** WhatsApp's servers, the other person's WhatsApp (they see the owner and are seen), the owner's
  primary phone and other linked devices (they ring too, and see what ZapFast answered), Android Telecom, the phone's
  cameras and GPU, Android's picture-in-picture and thermal reports.

## Constraints

- **Documents now, build later** (owner, 2026-12-22): only the intent, spec and plan are written now. Plan part 1
  (bridge, data, service, camera, renderer and core work, no screens) after the spec, and after item 25's plan part 1,
  which it builds on; part 2 (the screens) after the overhaul steps it touches (3a: the conversation's top bar; 3b: the
  Calls tab) and item 25's part 2. It is built in the owner's own Claude Code session, after item 25 is built.
- **Work it meets** (checked 2026-12-24 on `main` and the open pull requests):
  - **Item 25** (TR-068, change 040, spec accepted, PR 98): this item builds on its call service, call state, Telecom
    registration, ringing screen, call screen, return bar, notifications, quick replies, locked-chat rules and
    permission card. It undoes three of its "until item 26" rules: video offers taking the phone-only path (its second
    fork pull request), the hidden video buttons, and the "aren't in ZapFast yet" note. Item 25's spec decided that
    the core opens no camera at any phase in the `core` build; this item's seam is where camera frames come from
    instead.
  - **Item 14** (TR-056, change 029): its proximity and earpiece handling, shared with item 25, is off while a camera
    is on.
  - **Item 13** (TR-055, change 028): its Camera button opens the phone's own camera app and asks for no camera
    permission, so this item is the first to ask for it. A video call stops any open camera use there.
  - **Item 23** (TR-066, change 038): a video call from a locked chat rings as "Locked chat", as item 25 decided for
    voice; `FLAG_SECURE` screens are item 23's, and picture-in-picture shows the call, not a locked chat.
  - **Item 31**: group video calls and their tile grid; this item stays 1:1.
  - **Items 29 and 30**: the accessibility audit and the 7-day soak include a video call; the soak's heat and battery
    numbers come from this item's steps.
- **One fork change, bundled** (TR-036), if the owner agrees (question 1): the camera seam (TRD §4, "`CameraSource`")
  so the app's CameraX frames reach the core's encoder and the peer's decoded picture reaches the app as raw planes,
  plus taking 1:1 video offers off item 25's phone-only path. It touches the core's call and camera files, which item
  25's fork pull requests also touch, so it is rebased on them and goes in after them; it touches no command list
  beyond the one switch item 25 adds.
- **The real account and other people.** A video call shows the owner's camera to a real person. Hands-on runs call
  only the people and chats the owner names for that run (question 10). No real call picture goes into a screenshot,
  recording, log or commit; CI and screenshot tests use `FakeCoreBridge` and DESIGN §12 sample data, with a drawn
  placeholder for the pictures (as the mock's art is).
- **New permissions:** the camera (asked at the first video call), and the `camera` foreground-service type while the
  camera is on (TRD T-14). Picture-in-picture is declared on the activity; no new runtime permission.
- **What must not change:** item 25's voice call behaviour and screens; the call rows in the conversation and the
  "Missed video call" line in the chat list; the layering rules (TRD §6.2).
- Names, numbers and pictures never go into logs, fixtures, screenshots or commits (PRD F-SEC-8); call video is never
  recorded or stored.

## Open questions

For the owner, in one message. Each has a recommendation.

1. **Who owns the camera.** The TRD (T-12) has ZapFast open the camera through CameraX and hand the core its frames,
   which the core encodes and sends as it does on desktop, and has the core hand back the other person's picture as
   raw planes for the phone's GPU to draw. That needs one fork change (the camera seam, plus taking video offers off
   item 25's phone-only path). There is no other way to send a picture: the core opens no camera on Android.
   Recommendation: yes, as this item's one fork change, rebased on item 25's two.
   **Answer (owner, 2026-12-24):** yes.

2. **Where to place video calls.** A video call button (`videocam`) beside the voice call button on the conversation's
   top bar, in contact info, and on each New call picker row; on the Calls tab, each row's button calls back the way
   the call was made (DESIGN's "trailing call/video button"). Recommendation: yes.
   **Answer (owner, 2026-12-24):** yes.

3. **Answering a video call.** Answer starts with the camera on, as WhatsApp does, and the ringing screen shows no
   camera preview (the camera opens only after Answer, so nothing films the room while the phone rings on a table).
   Add a "Turn off camera" choice on the ringing screen to answer with the camera off? Recommendation: no extra choice;
   the camera button is one tap away once answered.
   **Answer (owner, 2026-12-24):** yes (no extra choice).

4. **Switching between voice and video.** In a voice call, the camera button asks the other person to switch, and
   says "Asking {first name} to switch to video…" until they do or stop. When they ask, show "{first name} wants to
   switch to video" with **Switch** (turns the owner's camera on) and **Not now**. In a video call, turning the camera
   off keeps the call; with both cameras off the voice call screen shows. Recommendation: yes.
   **Answer (owner, 2026-12-24):** yes.

5. **Picture-in-picture.** During a video call, Home, back and minimize shrink the call into a picture-in-picture
   window showing the other person (the owner's own picture left out, it is too small to help), with Mute and End
   buttons. The owner's camera keeps sending while the window is up; if the window is closed or the screen turns off,
   the camera turns off and turns on again when the owner comes back to the call. Voice calls keep item 25's return
   bar and do not use picture-in-picture. Recommendation: yes.
   **Answer (owner, 2026-12-24):** yes.

6. **Picture quality and heat.** The core sends 480p, 540p or 720p at 25 frames a second as the network allows, and
   the phone encodes in software. Cap at 540p by default, drop to 480p when Android reports the phone as warm
   ("moderate"), drop to 480p at 15 frames a second when hot ("severe"), and turn the camera off with a note at
   "critical"; the plan measures both phones in a 20-minute call, and if 720p stays cool the cap is raised then. Show
   "HD" in the top scrim when the other person's picture arrives at 720p or more. Recommendation: yes.
   **Answer (owner, 2026-12-24):** yes.

7. **The corner preview.** Draggable, snapping to the nearest corner, mirrored for the front camera as a mirror is
   (the other person sees it the right way round), starting on the front camera. Tapping it swaps it with the big
   picture, as WhatsApp does. Recommendation: yes.
   **Answer (owner, 2026-12-24):** yes.

8. **Camera permission.** Ask for the camera the first time a video call is placed, answered or switched to, with the
   microphone if item 25 has not asked yet. If the owner refuses, the call goes on as a voice call with the camera off
   and a snackbar "Camera access is off. Turn it on in Settings" with **Settings**. Recommendation: yes.
   **Answer (owner, 2026-12-24):** yes.

9. **Route and screen.** A video call starts on the speaker (or a connected headset), not the earpiece; the screen
   stays on and the proximity sensor is not used while either camera is on; turning both cameras off moves the route
   back to what item 25 would choose only if the owner has not picked one. The layout follows the phone's rotation.
   Recommendation: yes.
   **Answer (owner, 2026-12-24):** yes.

10. **Hands-on runs.** Video calls show a real person and the owner's room. Call and be called only by the test contact
    chat named for the run, with that person told before the run; check answered and declined elsewhere with the
    owner's primary phone; no screenshot or recording of a real call's picture (the walk is written down instead); no
    call to anyone else. Recommendation: yes.
    **Answer (owner, 2026-12-24):** yes.

## Revisions

- 2026-12-24: the owner's answers recorded under each question (yes to every recommendation, the camera seam
  fork change included; "proceed with your recommended options for all of them").
- 2026-12-24: accepted by the owner.
