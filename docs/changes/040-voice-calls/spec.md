# Spec: voice calls

**Status:** Draft
**EGM review:** not run
**Triage:** [TR-068](../../triage.md) · **Intent:** [intent.md](intent.md) · **Written:** 2026-12-22
**From:** [PRD §9.13](../../../PRD.md#913-calls-cal) F-CAL-1 to F-CAL-5, F-CAL-7, F-CAL-8, F-CAL-10 to F-CAL-13;
[PRD §9.14](../../../PRD.md#914-notifications-and-background-not) F-NOT-11 (the calls half);
[PRD §11.6](../../../PRD.md#116-calls), D-25; [TRD §7.10](../../../TRD.md#710-calls-f-cal-), T-11, §4, TR-6, TR-9;
[DESIGN](../../design/DESIGN.md) §11 "Calls", "VoiceCall", "IncomingCall", "Notifications" (Calls rows), §6 "Call
controls" · [build order](../../README.md#build-order) item 25
**Modules:** [06 Calls](../../system-review/06-calls.md),
[08 Notifications and system integration](../../system-review/08-notifications-and-system.md),
[03 Conversation and messaging](../../system-review/03-conversation-and-messaging.md),
[02 Chat list and organization](../../system-review/02-chat-list-and-organization.md),
[05 Chat info, groups and contacts](../../system-review/05-chat-info-groups-and-contacts.md),
[10 Platform](../../system-review/10-platform.md)

<!-- Status becomes: Accepted (owner, YYYY-MM-DD) | Superseded by change NNN.
     EGM review becomes the result line written by the egm-gate skill, or: skipped (role, YYYY-MM-DD): reason.
     It must be one of those two before the status is Accepted.
     Behaviour as a user or caller sees it. How to build it belongs in plan.md. -->

## Summary

ZapFast places, rings for and answers 1:1 WhatsApp voice calls. A call button on the conversation's top bar, in
contact info, on each Calls row and in New call starts one; an incoming call rings as an Android call, over the lock
screen and as a call notification, with Answer, Decline and decline-with-a-message. In the call, the VoiceCall screen
shows the person, the timer and the state, with mute, the audio route and End; Android's own call handling routes the
sound, puts the call beside mobile calls and turns the screen off at the ear. The Calls tab lists calls with All and
Missed filters, missed calls get a notification and a badge, and when the official WhatsApp app is on the same phone
ZapFast asks once which app rings.

## Words used here

- **From [spec 019](../019-media-receive/spec.md#words-used-here) and [spec 036](../036-contacts-and-new-chat/spec.md#words-used-here):**
  the owner, the core, the fork, the bridge, the fake core, the primary phone, this device, connected, a person's
  name (the F-CON-1 rule) and their first name, the test contact chat, design words, numbering, step 3a and step 3b.
- **A call:** one 1:1 WhatsApp voice call, from the first ring or the first tap of a call button to its end. **The
  live call** is the one call ZapFast is in or ringing for; the core allows one at a time.
- **The call's phase:** where the core says the live call is: placing (ZapFast is sending the offer), dialing (the
  offer is sent), ringing (the other person's phone rings), incoming (it rings here), connecting, active (both sides
  hear each other), ended or failed.
- **The outcome:** how a call ended, as the core reports it and the call log stores it: answered, answered on another
  device, missed, declined, declined on another device, busy, failed, no answer, connection lost.
- **The call log:** the core's list of call entries, newest first, at most 500 (it reads them from the call messages
  it keeps, its own and the ones the primary phone syncs). **The Calls list** is the Calls tab's view of it.
- **An Android call:** a call Android's own call handling (Telecom, self-managed) knows about, so it gets the ongoing
  call chip in the status bar, audio routes and its place beside mobile calls. **A mobile call** is a call on the
  phone's SIM.
- **The route:** where the call's sound goes: the earpiece ("Phone"), the speaker, a Bluetooth headset or a wired
  headset.
- **The call screen:** VoiceCall (DESIGN §11). **The ringing screen:** IncomingCall (DESIGN §11), over the lock screen
  or inside ZapFast.
- **The quick replies:** the four preset messages and "Write your own" of decline-with-a-message (intent question 5).
- **A locked chat:** a chat locked on the primary phone or with item 23's Lock chat.
- **Spec question N** is a question in this spec's "Questions for the owner"; **intent question N** is one in
  [the intent](intent.md).

## Decisions taken from the intent

- Android owns the microphone and speaker; the fork gets the audio frame seam (`CallAudioIo`, TRD §4) so the phone's
  voice-call path, with its echo cancelling, noise suppression and gain control, carries the call (intent question 1).
- When the official WhatsApp app is on this phone, a separate one-time sheet asks which app rings; the answer is kept
  in Android's switches (intent question 2).
- An incoming video call rings as a video call and is answered as voice, camera off, until item 26 (intent question
  3; see spec question 2 for what happens if WhatsApp refuses it).
- A group call shows a quiet notification to answer on the phone, until item 31 (intent question 4).
- Decline with a message declines the call, then sends an ordinary text to that chat (intent question 5).
- Deleting from the Calls list removes the row on ZapFast only (intent question 6).
- Video buttons are hidden until item 26; a past video call's row calls back with voice (intent question 7).
- The Calls badge counts missed calls since the Calls tab was last opened (intent question 8).
- The microphone is asked for at the first call, shared with item 14's voice notes; a card on the Calls tab appears
  when full-screen notifications are off; onboarding is unchanged (intent question 9).
- Hands-on runs call only the test contact chat named for the run, as AC-27 lists (intent question 10).

## Slices

The plan may build these one after another; each works without the next. (Slices are not the plan's part 1 and
part 2, which split bridge, data and service work from screens.)

- **Slice A, placing a call:** the call service, the Android call, the audio, the call screen, routes, the ear,
  leaving the screen and the ongoing notification, mobile calls, the call button in the conversation and contact info.
- **Slice B, ringing:** the Calls channel, the call notification, the ringing screen, answer, decline, the quick
  replies, answered or declined elsewhere, video and group calls before items 26 and 31, locked chats, which app
  rings.
- **Slice C, the Calls tab:** the Calls list, filters, call back, delete from the list, New call, the full-screen card.
- **Slice D, missed calls:** the Missed calls channel and its notification, and the nav bar's badge.

## What will change

### The call service (slice A)

- **One live call at a time,** as the core allows. While one is up, every call button reads as unavailable
  ("You're already on a call" when tapped).
- **Each call is an Android call** from its first ring or first tap to its end, so Android shows the ongoing call
  chip, routes the sound and puts ZapFast calls and mobile calls beside each other (F-CAL-4).
- **A call keeps ZapFast running** while it lasts, with its own call notification (below), whether or not the
  connection service's notification (change 006) is showing. The connection service's own notification and lifecycle
  do not change.
- **Not connected:** a call button tapped while ZapFast is not connected shows a snackbar **"Connect to WhatsApp to
  make a call"** and places nothing. A call that loses the connection ends as the core says (connection lost).
- **Unlinked:** a live call ends, and every call notification and screen closes, as the rest of the app does (spec
  007).

### Placing a call (slice A, F-CAL-2)

- **Where:** a voice call button (`call`, spoken "Voice call") on the conversation's top bar of a 1:1 chat, before
  the overflow (step 3a's top bar); in contact info's action group after Message and Search, as **Voice** (`call`)
  (item 21 left the place); on each 1:1 row of the Calls list; and on each row of New call. Groups, the "You" chat,
  broadcasts and channels have none. A blocked person's conversation and contact info show the button; a tap shows
  **"Unblock {first name} to call them"**.
- **A tap** opens the call screen at once with **"Calling…"**, then **"Ringing…"** once the other person's phone
  rings, **"Connecting…"** once they answer, and the timer once the call is active.
- **The microphone** is asked for on the first call if not granted (intent question 9). If refused, the call is not
  placed and a snackbar reads **"Allow the microphone to make calls"** with **"Settings"**, which opens ZapFast's app
  settings.
- **End before it connects:** End at any point before active cancels the call; the other person's phone stops
  ringing. The screen closes at once.
- **How it ends** (shown on the call screen for 2 seconds, then it closes; the words are ZapFast desktop's):
  - the other person hangs up or the owner taps End after it was active: **"Call ended"**;
  - no answer: **"No answer"**; they are on another call: **"Busy"**; they declined: **"Declined"**;
  - it could not connect, or was lost before it was active: **"Couldn't connect"**; lost while active:
    **"Connection lost"**.
- **Placing from a blocked or unknown number** follows WhatsApp: the core reports how it ended.

### The call screen (slice A, F-CAL-5; DESIGN VoiceCall)

Top to bottom, as DESIGN VoiceCall draws it:

- **Background:** `surfaceContainerLow` with the giant SoftBurst in `primaryContainer` at 35 % opacity, turning once
  every 40 seconds.
- **Top row:** **minimize** (`keyboard_arrow_down`, spoken "Back to ZapFast"), which leaves the call screen (below);
  **"End-to-end encrypted"** with `lock`. DESIGN's add-person button is left out until item 31.
- **Hero:** the person's photo (item 21's photos) or initials in a Cookie9 196 `primaryContainer` with a 220 `primary`
  ring. While the call is active it breathes with the other person's voice: it grows a little with their loudness, at
  most 6 %, and settles when they are quiet.
- **Name** in `screenTitle`, cut with "…" on one line (two lines at 200 % text).
- **State line** in `titleLarge` with tabular numbers: "Calling…", "Ringing…", "Connecting…", then the timer
  ("0:07", "12:34", "1:02:03"), then the end words.
- **Route chip:** the current route, as "Phone", "Speaker", the headset's name, or "Wired headset", with its icon.
- **Notes under the chip,** one at a time, in `bodyMedium`:
  - muted: **"You're muted"**;
  - the core says no sound is arriving from the other person: **"No sound is arriving from {first name}"**; it says
    sound arrives but cannot be played: **"{first name}'s audio isn't getting through"**. Each goes when the core
    says the sound is back;
  - the other person asks to turn the call into a video call: **"{first name} wants to switch to video. Video calls
    aren't in ZapFast yet."** It goes when they stop asking;
  - an incoming video call answered as voice (below): **"You answered with your camera off. Video calls aren't in
    ZapFast yet."**
- **Controls** (DESIGN §6 "Call controls") in the `surfaceContainerHigh` container with radius 40: a connected button
  group, 72 dp tall, of **Mute** (`mic`, spoken "Mute"; when muted `mic_off` filled on `primaryContainer`, spoken
  "Unmute") and **the route button**; under it the full-width **End** pill (`call_end` filled on `error`, 72 dp,
  spoken "End call"). DESIGN's camera and more buttons are left out until item 26 (intent question 7).
- **The route button:** with only the earpiece and the speaker available, it switches between them (`volume_up`,
  "Speaker", active on `primaryContainer` when on). With a headset too, it opens a sheet **"Audio"** listing each
  route Android offers ("Phone", "Speaker", each Bluetooth headset by name, "Wired headset") with the current one
  ticked; a tap switches and closes the sheet.
- **Reduced motion:** the SoftBurst does not turn and the hero does not breathe.
- **The screen stays on** while the call screen shows, except at the ear (below).

### Audio and routes (slice A, F-CAL-4; intent question 1)

- **The sound goes through the phone's voice-call path:** the phone's echo cancelling, noise suppression and gain
  control are used where the phone has them; where it has no echo cancelling, the core's own is used instead. Which
  one each of the two phones uses is set by the echo check (TR-6, AC-21).
- **Starting route:** a connected Bluetooth or wired headset if there is one, else the earpiece. A headset connected
  during the call takes the sound; one removed gives it back to the earpiece (Android's own rule).
- **A route Android cannot use** (a headset that drops) falls back as Android decides; the route chip follows.
- **Volume** keys set the call volume during a call.
- **Other sound:** a call takes the sound for voice communication: a voice note or audio file playing pauses and does
  not resume (item 14's rule); a voice note being recorded pauses, locked in the panel (item 14's AC-14); other apps'
  sound pauses or ducks as Android decides.
- **Nothing is recorded or kept:** call audio is never stored, logged or written to a file.

### At the ear (slice A, F-CAL-7)

- **On the earpiece,** holding the phone to the ear (the proximity sensor reads near) turns the screen off and
  touches do nothing; taking it away turns the screen on. On the speaker or a headset the sensor is not used. This is
  the same handling item 14 uses for voice notes; whichever item is built first writes it.

### Leaving the call screen (slice A)

- **Minimize, system back or Home** leave the call screen; the call goes on.
- **The ongoing call notification** (Android's call style, on the **Calls** channel without sound while the call is
  up): the person's name and photo, **"Ongoing voice call"** with the running time (or "Calling…" before it is
  active), and **"Hang up"**. A tap brings the call screen back. It goes when the call ends.
- **Android's ongoing call chip** in the status bar shows while the call lasts; a tap brings the call screen back.
- **Inside ZapFast,** a bar at the top of every screen (spec question 3) reads **"Return to call · 2:14"** (or "Return
  to call" before it is active) on `primaryContainer`; a tap brings the call screen back.
- **App lock** (item 23): the call screen and the ringing screen show without unlocking ZapFast; going from them to
  any other ZapFast screen asks for app lock as opening ZapFast does.

### Mobile calls (slice A, F-CAL-4)

- **A mobile call arrives during a ZapFast call:** Android shows it with its own call waiting. Answering it holds the
  ZapFast call (spec question 1): ZapFast stops sending the owner's microphone and stops playing the other person's
  sound, the call screen and notification read **"On hold"**, and the call stays up. When the mobile call ends, the
  ZapFast call resumes. Declining it changes nothing.
- **A ZapFast call arrives during a mobile call:** it rings as call waiting (a short tone, the call notification and
  the ringing screen, no ringtone). Answer holds the mobile call, as Android does; Decline declines the ZapFast call.
- **The other person is not told** of a hold; the core has no way to say it. They hear silence.

### Ringing (slice B, F-CAL-3)

- **The Calls channel** ("Calls", id `calls`): high importance, the phone's default ringtone, vibration, shown on the
  lock screen. The owner can change its sound or turn it off in Android's settings.
- **An incoming call** posts the call notification (Android's call style for an incoming call): the person's name and
  photo, **"Incoming voice call"** (or **"Incoming video call"**), **Decline** and **Answer**. The ringtone and
  vibration follow the phone's ringer mode and Do Not Disturb as Android applies them to the Calls channel.
- **The ringing screen** (DESIGN IncomingCall) shows at once over the lock screen when the phone is locked or the
  screen off (Android's full-screen notification), and as a full screen inside ZapFast when ZapFast is in front.
  When the owner is using another app, the call notification shows on top as a heads-up instead, and a tap on it
  opens the ringing screen.
- **The ringing screen,** top to bottom: `surfaceContainerLowest` with the rotating Sunny halo; the chip **"ZapFast ·
  voice call"** (`bolt` filled, `primary`); the person's photo or initials in a breathing Clover 200; the name in
  `displayHero`; **"Incoming voice call"**; the quick-reply chips; **Decline** (88 dp pill, `error`, `call_end`) and
  **Answer** (88 dp, radius 30, `primary`, `call`). Reduced motion stops the halo and the breathing.
- **It stops ringing** when the owner answers or declines, when the caller gives up, when the call is answered or
  declined on another device, or when WhatsApp ends it; if the core hears none of these, after 2 minutes (the core's
  limit). A call that stops ringing unanswered here is missed (slice D), except when answered or declined elsewhere.
- **A second call while one is up** is refused by the core: the caller hears it as declined, and nothing rings here.

### Answer and decline (slice B)

- **Answer** (on the notification or the ringing screen) asks for the microphone first if not granted; once granted
  the call is answered and the call screen opens with "Connecting…", then the timer. If refused, it keeps ringing and
  the ringing screen reads **"Allow the microphone to answer calls"**; Decline still works.
- **Decline** refuses the call: the caller sees it declined, the other devices stop ringing (WhatsApp's own rule),
  and the call is logged as declined.
- **Over the lock screen,** answering does not need the phone unlocked; the call screen shows over the lock screen,
  and leaving it shows the lock screen.

### Decline with a message (slice B, F-CAL-11; intent question 5)

- **The quick replies** on the ringing screen, as chips: **"Can't talk now. Call you later?"**, **"I'll call you
  right back."**, **"I'm on my way."**, **"Can't talk now. What's up?"**, and **"Write your own"** (`edit`).
- **A preset chip** declines the call, then sends that text to the person's chat as an ordinary message from the owner
  (spec 018's sending). The ringing screen closes.
- **"Write your own"** opens a text field with **Send** over the ringing screen, the call still ringing; Send declines
  and sends the text; an empty field cannot be sent; back returns to the chips. If the call stops ringing while the
  owner types, the text is kept in the field with **Send** still offered; sending it then only sends the message.
- **A message that fails** ends as any failed send does (spec 018's "Not sent", item 16's "Message not sent").
- **Not on the call notification:** the quick replies are only on the ringing screen.

### Answered or declined elsewhere (slice B, F-CAL-8)

- **A call answered or declined on the primary phone or another linked device** stops ringing here: the call
  notification and the ringing screen go, and the call is logged as answered or declined on another device. It is
  not a missed call.
- **If the call screen is open** when it happens (a race between two devices), it shows **"Answered on another
  device"** or **"Declined on another device"** for 2 seconds and closes.

### Video and group calls before items 26 and 31 (slice B; intent questions 3, 4 and 7)

- **An incoming video call** rings as above with **"Incoming video call"** and the chip **"ZapFast · video call"**.
  Answer joins with the camera off; the call screen shows the note above. The other person's picture is not shown.
  If WhatsApp does not allow it, see spec question 2.
- **Placing a video call** is not offered anywhere; a past video call's call button places a voice call.
- **An incoming group call** does not ring here and sends nothing to WhatsApp, so the primary phone keeps ringing: a
  notification on the Calls channel, posted without sound, reads the group's name and **"Group voice call · answer on
  your phone"** (or "Group video call · answer on your phone"). It goes when the call ends, and the call is logged.

### Calls from locked chats (slice B; spec question 4)

- **A call from a locked chat** rings with **"Locked chat"** in place of the name and the `lock` icon in place of the
  photo or initials, on the call notification, the ringing screen, the call screen and the ongoing notification. The quick
  replies are offered.
- **Its rows are left out of the Calls list,** as item 23 keeps locked chats out of search; its missed call posts
  **"Missed call"** with **"Locked chat"** and no actions, and a tap opens item 23's Locked chats folder after
  authentication.

### Which app rings (slice B, F-NOT-11; intent question 2)

- **When the official app is installed** and ZapFast is linked, the first time the chat list opens after item 16's
  sheet was answered or closed (or, if item 16 never asked, the first time after this change), one sheet asks once:
  - Title **"Which app should ring for calls?"**; text **"WhatsApp is also on this phone. If both ring, you'll hear
    each call twice."**
  - **ZapFast:** **"Turn off WhatsApp's call notifications so only ZapFast rings."** with **Open WhatsApp settings**,
    which opens Android's notification settings for the official app.
  - **WhatsApp:** **"Turn off ZapFast's Calls channel so only WhatsApp rings."** with **Open ZapFast settings**,
    which opens Android's notification settings for ZapFast.
  - **Not now** closes it.
- **It is asked once,** as item 16's sheet is; item 28's Settings › Notifications will show the same choice.
- **With the Calls channel off,** an incoming call shows no ringing screen and no notification and is not an Android
  call; it is still logged, and if no device answers it posts a missed call unless Missed calls is off too. Placing
  calls still works.

### The Calls tab (slice C, F-CAL-1, F-CAL-13; DESIGN Calls)

- **Title row** "Calls" in `screenTitle` (step 3b's title bar), with the connected filter group **All | Missed**
  under it.
- **Rows,** newest first, from the call log, one row per call:
  - the avatar (photo or initials; a group's for a group call);
  - the name, by the F-CON-1 rule, in `error` when missed (a group call shows the group's name);
  - the direction icon: `call_received` (`tertiary`) for an incoming call answered, `call_made` (`primary`) for one
    the owner placed, `call_missed` (`error`) for a missed one; declined and answered or declined on another device
    use `call_received`;
  - the time and length: **"Today, 09:15 · 12 min"**, **"Yesterday, 21:02 · 45 sec"**, **"Mon, 14:30"**, **"12 Dec,
    10:00"**, **"12 Dec 2025, 10:00"** for an earlier year; the length only for answered calls, in whole minutes from
    one minute, seconds under it, "1 hr 5 min" from an hour;
  - for a video call, "Video" before the time ("Video · Today, 09:15").
  - the trailing tonal call button (`call`, spoken "Call {name}") on 1:1 rows, which calls back with voice. Group
    rows have none.
- **A tap on a row** opens the person's contact info (item 21), or the group's conversation for a group row.
- **Missed filter:** missed calls only (not declined, not answered elsewhere). **All** is the default each time the
  tab opens.
- **Empty:** All: **"No calls yet"** with **"Calls you make and get here or on your phone show up here."**; Missed:
  **"No missed calls"**.
- **Live:** a new call, a name or photo change and a call logged from the primary phone appear in place without
  moving the scroll position more than the new row needs.
- **Locked chats** are left out (above).

### Delete from the list (slice C, F-CAL-1; intent question 6)

- **A long-press on a row** asks **"Delete this call from the list?"** with **"Removes it from this list on ZapFast
  only. It stays in the chat and on your phone."**, **Cancel** and **Delete**.
- **Delete** removes the row from the Calls list on this device; it is not sent to WhatsApp. The call row in the
  conversation and the chat list's preview stay. A deleted call never comes back to the list, also after a restart;
  the record goes on unlink.

### New call (slice C, F-CAL-13)

- **The FAB** (`add_call`, Medium, spoken "New call") on the Calls tab opens **New call**: item 21's contact list
  with its A–Z scroller and search, titled **"New call"** with **"{n} contacts"**, each row with a call button
  (`call`) at its end. A tap on a row or its button calls that person. The top rows of New chat (New contact, Join
  via invite link) and its typed-number "Message" row are not shown.
- **Empty:** item 21's empty words.

### Full-screen notifications (slice C; intent question 9)

- **When Android does not let ZapFast show full-screen notifications** (Android 14 lets the owner turn it off), a
  card at the top of the Calls tab reads **"Calls can't show on your lock screen"** with **"Allow full-screen
  notifications so calls ring over the lock screen."** and **"Allow"**, which opens that Android setting. It goes as
  soon as it is allowed. Calls still ring as a heads-up notification.
- **Notifications off** for ZapFast: item 16's rules; nothing more here.

### Missed calls (slice D, F-CAL-10, F-CAL-12)

- **The Missed calls channel** ("Missed calls", id `missed_calls`): default importance (sound, no pop-up), with a
  badge.
- **A call missed here** (it rang here live and no device answered or declined it) posts one notification per chat:
  the person's name and photo, **"Missed voice call"** (or "Missed video call"), or **"3 missed calls"** for more
  than one, with the time of the last; actions **"Call back"**, which places a voice call, and **"Message"**, which
  opens the chat. A tap opens the Calls tab.
- **It goes** when the Calls tab or that chat is opened, when Call back is tapped, when a call with that person is
  answered or placed, and on unlink.
- **Only live calls post:** a missed call learnt later, from the primary phone's history or while ZapFast was not
  running, posts nothing (item 16's live-only rule); it is in the Calls list and counts in the badge.
- **The badge** on the nav bar's Calls item (DESIGN Chats, `error`) counts missed calls whose time is after the Calls
  tab was last opened and after linking; "99+" over 99. Opening the Calls tab, or a tap on the missed-call
  notification, clears it. No badge at 0.

### Permissions

- **The microphone** (shared with item 14), **managing its own calls** through Android's call handling, **a phone
  call foreground service** (and its microphone type once answered), **full-screen notifications**, and **keeping the
  screen off at the ear**. Notifications are item 16's. No contacts, phone-state or Bluetooth permission
  **[VERIFY: that Android names Bluetooth headsets for the route sheet without the nearby-devices permission]**.

### Accessibility

- Every button reads its spoken label as listed; Answer and Decline are buttons, not swipes.
- TalkBack announces each phase change ("Ringing", "Connected", "Call ended") and the notes; the timer is read when
  focused, not announced each second.
- The route sheet is a list of radio items. The Calls list rows read "{name}, missed call, today 09:15" (direction
  and state in words, not only by colour).
- Haptics (DESIGN §7): `CONFIRM` on Answer and End, `TOGGLE` on Mute and the speaker switch.

### Bridge (module 10)

What a caller sees; the plan says how.

- **Commands:** place a voice call to a chat; answer; decline; hang up; mute and unmute; load the call log; hold and
  resume (local only, spec question 1); and the audio frame exchange: the app hands microphone frames to the core and
  takes the other person's frames from it, with whether the phone's own echo cancelling is on.
- **Events:** the live call (phase, direction, video, when it became active, muted, the video request, the outcome,
  the peer's audio state, whether it is a group call, the other person's loudness for the hero), the group call
  that rings on the phone only, and the call log (each entry's chat, direction, video, outcome, time, length and
  whether it is a group call).
- **Not used on Android:** the core's microphone, speaker and camera choice commands and its device list; Android's
  call handling chooses routes.
- **Delete from the list** is kept by the app, not the core.
- The fake core does each of these, including every phase and outcome, the elsewhere outcomes, the peer's audio
  states, group and video offers, refusals and not connected.

### The fork change (module 10; intent question 1)

One fork pull request, rebased on items 13 to 21's fork changes and going in after them:

1. **The audio seam** (`CallAudioIo`, TRD §4): on Android the call engine takes the owner's microphone frames from
   the app and gives the other person's frames back, instead of opening the desktop audio devices; the check that
   refuses a call with no microphone or speaker is left to the app; the core's own echo cancelling is off when the
   app says the phone's is on, and on otherwise. Desktop behaviour is unchanged.
2. **Answering a video offer as voice** (intent question 3): the core answers a video offer with the camera off and
   no video sent or shown, where today it refuses an answer without a camera. **[VERIFY: that WhatsApp keeps such a
   call up; spec question 2 says what happens if not.]**
3. **Group calls off in ZapFast's build:** the core's group-call switch is off in the `core` build, so a group offer
   rings on the phone only (the core's own path for it) and nothing is sent to WhatsApp. Item 31 turns it on.

## What will not change

- **The call rows in the conversation** and the "Missed voice call" line on the chat list, as items 7 and 9 built
  them.
- **The connection service** (change 006): its notification and lifecycle.
- **Video calls** (F-CAL-6, the camera and flip buttons, picture-in-picture): item 26. **Group calls** (F-CAL-9),
  call links and the add-person button: item 31.
- **Call details screen** (WhatsApp's per-call page): not offered; a row opens contact info.
- **Merging repeated calls** from one person into one row: not done; one row per call.
- **Who can call the owner** (the account's Calls privacy, which the core has): offered on item 23's Privacy screen
  if the owner agrees (spec question 5), not on the Calls tab.
- **Ringtone choice in ZapFast:** Android's channel settings only; item 28 links to them.
- **Onboarding:** no new step (intent question 9).
- **Other people's data:** nothing about a call beyond what the core keeps is stored; call audio is never kept.

## Rules and edge cases

- **Two taps** on a call button place one call; two taps on Answer answer once; Answer and Decline together: the
  first wins.
- **A call button tapped while a call is up** shows "You're already on a call" and places nothing.
- **Answer while placing:** impossible, the core allows one call; a second call is refused by the core.
- **The other person calls back while ZapFast is still showing "Call ended":** the ringing screen replaces the call
  screen.
- **ZapFast not running** when a call arrives: the connection service has the core running (change 006); a call that
  arrives while ZapFast was stopped and the core is not running does not ring here (the phone rings) and shows in the
  Calls list once the core catches up.
- **Battery saver or Doze:** a call rings only if the connection is up, as messages arrive (change 006).
- **A very long name** is cut as the call screen says; the notification lets Android cut it.
- **A person with no name** shows their number, or "Unknown" for someone with only a privacy id (F-CON-1).
- **A call from someone not saved** rings with their name by the F-CON-1 rule ("~Ada" or the number).
- **A blocked person** cannot call (WhatsApp's rule); placing a call to them asks to unblock first.
- **Rotation and folding:** the call screen and ringing screen keep their state; they are laid out for portrait and
  landscape.
- **Logs:** each call action logs its kind, phase and outcome only: no id, name, number, quick-reply text or audio
  (PRD F-SEC-8). Fixtures and screenshots use DESIGN §12 sample data.

## Alternatives considered

- **Keep the core's own audio** (the desktop audio library on Android): no fork change, but none of the phone's echo
  cancelling or routing; the other person hears themselves on the speaker (intent question 1).
- **End the ZapFast call when a mobile call is answered:** simpler, but a short mobile call drops a long WhatsApp
  call; the hold keeps it (spec question 1).
- **Decline a video call with "answer on your phone"** instead of answering as voice: no fork change, but the owner
  could not take a video call here at all until item 26 (intent question 3; kept as the fallback in spec question 2).
- **Quick replies on the call notification:** Android's call-style notification has room for Answer and Decline only.
- **Show locked chats' calls by name:** item 23 asks that a locked chat's name stays hidden (spec question 4).
- **A per-call details screen:** more screens for little; contact info already shows the person and the chat.

## Risks and limits

- **A call reaches a real person** and every linked device; declining with a message sends a real message. Hands-on
  runs only with the test contact chat (AC-27).
- **Echo and latency** differ per phone (TR-6). Limited by the echo check on both phones (AC-21) before the defaults
  are set; the core's echo cancelling stays available.
- **The audio seam is new code in the fork's call engine.** Limited by keeping desktop behaviour unchanged, checked
  by the upstream tests under the `desktop` feature, and by the engine's existing frame channels.
- **Answering a video offer as voice is unproven** with WhatsApp; spec question 2 gives the fallback.
- **The hold is silent to the other person,** who may hang up; the core has no hold signal.
- **Missed calls while ZapFast's connection was down** only reach the list later; the primary phone still rings.
- **Full-screen notifications off** means no ringing screen over the lock screen; the Calls tab card says so.
- **Android's call handling differs per phone maker;** the OnePlus and the Moto are checked by hand (AC-22, AC-27).

## Acceptance criteria

| ID | When | Then | Checked by |
|---|---|---|---|
| AC-1 | Tap the call button in a 1:1 conversation, contact info, a Calls row, New call; in a group, the "You" chat, a blocked chat | The call screen opens with "Calling…"; no button for groups and the "You" chat; the unblock snackbar for a blocked chat | UI test on the fake core |
| AC-2 | Each phase and outcome of a placed call; End before active | The state words and end words listed; the screen closes 2 s after the end; cancel stops the other phone ringing | View model tests on the fake core |
| AC-3 | A call button with the microphone not granted, granted, refused; not connected; a call already up | Asked once; placed; "Allow the microphone to make calls" with Settings; "Connect to WhatsApp to make a call"; "You're already on a call" | UI test on the fake core |
| AC-4 | The call screen while active: muted, the peer's audio stalled and silent, a video request, a video call answered as voice | The notes listed, one at a time; the hero breathes with the loudness; reduced motion stops the SoftBurst and the breathing | Screenshot tests light and dark, 200 % text, right to left; view model test |
| AC-5 | Mute and unmute | The core is told; the button and "You're muted" follow | View model test on the fake core |
| AC-6 | Routes with earpiece and speaker only; with a Bluetooth and a wired headset; a headset connected and removed mid-call | The speaker toggle; the "Audio" sheet with each route and the current one ticked; the chip follows Android's route | Unit test of the route rules; hands-on |
| AC-7 | Minimize, back and Home during a call; tap the ongoing notification, the status bar chip, the return bar; Hang up on the notification | The call goes on; each brings the call screen back; Hang up ends the call | UI test; hands-on |
| AC-8 | The phone at the ear on the earpiece, on the speaker, on a headset | Screen off and touches ignored only on the earpiece | Hands-on on both phones |
| AC-9 | A mobile call arrives during a ZapFast call and is answered, then ends; declined; a ZapFast call during a mobile call | "On hold", no sound either way, resumes after; nothing changes; call waiting, Answer holds the mobile call | Hands-on on both phones |
| AC-10 | An incoming call with the phone locked, the screen off, ZapFast in front, another app in front | Ringing screen over the lock screen; full screen inside ZapFast; heads-up notification whose tap opens the ringing screen | Hands-on; UI test of the ringing screen |
| AC-11 | Answer and Decline from the notification and the ringing screen; microphone not granted, refused | Answered with "Connecting…" then the timer; declined and logged; asked first; "Allow the microphone to answer calls" and still ringing | UI test on the fake core |
| AC-12 | Each preset quick reply; Write your own with text, empty, then the call stops ringing while typing; the send fails | Declined then the text sent to that chat; Send disabled when empty; the text kept and sent alone; "Not sent" and "Message not sent" | View model tests on the fake core |
| AC-13 | The caller gives up; answered and declined on another device, while ringing and with the call screen open; no word for 2 minutes | Ringing stops; elsewhere outcomes logged, not missed; the two "another device" words; missed after 2 minutes | View model tests on the fake core |
| AC-14 | An incoming video call; a past video call's call button | "Incoming video call" and "ZapFast · video call"; answered with the camera off and the note; a voice call placed | View model test on the fake core; hands-on |
| AC-15 | An incoming group voice and video call | No ringing here, nothing sent to WhatsApp; the silent notification with its words, gone at the call's end; logged | View model test on the fake core; Rust unit test of the fork switch |
| AC-16 | A call from a locked chat: ringing, answered, missed; the Calls list | "Locked chat" and the lock icon everywhere; left out of the list; "Missed call" with no actions opening the Locked chats folder | View model test on the fake core |
| AC-17 | The which-app sheet with the official app installed and not, before and after item 16's sheet; each choice; Not now; the Calls channel off and an incoming call | Shown once at the right time; each button opens its settings; nothing rings, the call is logged and missed calls still post | UI test; unit test of the once rule |
| AC-18 | The Calls list with 0, 1 and 500 entries; each outcome, direction and video; times today, yesterday, this week, this year, an earlier year; lengths 45 s, 12 min, 65 min | Rows, icons, colours and words as listed; the empty words for All and Missed; Missed shows missed only | View model tests; screenshot tests light and dark, 200 % text, right to left |
| AC-19 | Tap a 1:1 row, a group row, a row's call button; long-press and Delete, Cancel; restart; unlink | Contact info; the group's chat; a voice call; the row gone on ZapFast only and kept gone after restart; the record gone on unlink | UI test on the fake core |
| AC-20 | New call with contacts, with none, searching; tap a row and a row's button | Item 21's list titled "New call" with the count; the empty words; a voice call placed | UI test on the fake core |
| AC-21 | The echo check (TR-6) on the OnePlus and the Moto: earpiece, speaker and Bluetooth, the phone's echo cancelling on, then the core's | The other side hears no echo of themselves; the defaults recorded per phone | Hands-on checklist |
| AC-22 | Full-screen notifications allowed and not | No card; the card with its words and Allow opening the setting, gone once allowed; calls still ring as heads-up | UI test; hands-on on Android 14 or later |
| AC-23 | A call missed live; three from one person; a missed call learnt from history; Call back and Message; opening the Calls tab or the chat; answering a call with that person | The notification's words and actions; one per chat with the count; nothing posted for history; each removes it | View model tests on the fake core |
| AC-24 | Missed calls before and after the Calls tab is opened; after linking; 120 missed | The badge counts only those after the last opening and after linking; cleared by the tab or the notification tap; "99+" | View model test |
| AC-25 | The bridge on sample data | Every command reaches the core; each event maps, including every phase, outcome and the group flag; the audio frames pass both ways; `Debug` printing shows no id, name, number or audio | Rust unit tests in `zapfast-ffi` |
| AC-26 | The fork change under the `desktop` feature and the `core` feature | Desktop tests pass unchanged; with the seam, frames reach the engine and back; a video offer answers with the camera off; group offers ring on the phone only | The fork's Rust tests |
| AC-27 | Hands-on on the owner's phone (intent question 10) | Only with the test contact chat, named for the run, the person told beforehand: place, ring, answer, decline, decline with a message, mute, routes, the ear, hold with a mobile call; answered and declined elsewhere with the primary phone; no other calls and no group call | Hands-on checklist |
| AC-28 | Logs during every call action | No id, name, number, quick-reply text or audio | Unit tests of `toString`s; logcat on the phone |
| AC-29 | TalkBack on the call screen, the ringing screen, the route sheet and the Calls list; app lock on during a call and a ring | Labels and announcements as listed; the screens show without unlocking; other screens ask for app lock | TalkBack check on the phone; UI test |

## Concerns

- **DESIGN VoiceCall** draws an add-person button, a camera button and a more button; this spec leaves them out until
  items 31 and 26 (intent question 7), and adds the notes under the route chip and the "On hold" state. **DESIGN
  IncomingCall** draws quick-reply chips "+ edit"; this spec names the four presets and "Write your own". **DESIGN
  Calls** draws a trailing call/video button; this spec shows the call button only. The plan updates DESIGN §11's
  lines to match.
- **PRD F-CAL-2** lists video calls; they come with item 26 (intent question 7, owner's yes). **F-CAL-4's** "hold"
  is a local hold here (spec question 1). **F-CAL-1's** long-press delete removes the row on ZapFast only (intent
  question 6).
- **TRD §7.10** says onboarding checks full-screen notifications; this spec uses the Calls tab card instead (intent
  question 9). It names `IncomingCallActivity`, `CallService` and `CallAudioEngine`; the plan keeps those names. The
  plan updates TRD §7.10's onboarding line.
- **Item 16** (spec 031) owns the notification code, the which-app sheet for messages and the live-only rule this
  spec follows; this spec adds the Calls and Missed calls channels it left here and its own sheet after item 16's.
- **Item 21** (spec 036) owns contact info and the contact list; this spec adds Voice to contact info's action group
  and reuses the list for New call.
- **Item 14** (spec 029) owns the proximity and earpiece handling for voice notes and the microphone request; whichever
  item is built first writes the shared parts. A call pauses item 14's playback and recording by its own rules.
- **Item 23** (change 038) asked this item to set the locked-chat rule (spec question 4) and left who can call to
  this item (spec question 5); its app lock lets calls ring and answer (its intent question 2).
- **Core behaviour checked** against the fork's `android-core` branch at f3e6f0b: the commands `StartCall`,
  `AnswerCall`, `DeclineCall`, `HangupCall`, `SetCallMuted`, `LoadCallLog` and the events `Call`, `PhoneOnlyCall`,
  `CallLog` exist (`src/backend.rs`) and run in the `core` build; the outcomes are the core's `CallStatus`; the
  core refuses a second offer while a call is up (`src/backend/worker/calls.rs`, `call_busy`); a ring lapses after
  `RING_LIMIT`, 120 s (`src/calls.rs`); answering a video offer without a camera is refused today
  (`require_video`); group calls are on (`GROUP_CALLS_ENABLED`). The core has no hold, no delete-from-log and no
  decline-with-message command; this spec needs none of them in the core.
- **The fork change** touches the core's call engine and call audio files, which no other item's fork change touches,
  and the command lists in `src/backend.rs` and the worker, which items 13 to 21's fork changes also touch; it is
  rebased on theirs and goes in after them.
- **Overlaps** (2026-12-22): step 3a owns the conversation's top bar where the call button goes; step 3b owns the
  Calls tab's title bar, filters, FAB and the nav bar where the badge goes; items 22 and 24 have nothing in common
  beyond the shared bridge files. None of their documents is edited here.

## Questions for the owner

1. **Hold during a mobile call.** The core cannot put a WhatsApp call on hold. When you answer a mobile call during a
   ZapFast call, hold it on this phone only (your microphone and their sound stop, the call stays up, and resumes
   after), instead of ending it? Recommendation: hold; the other person hears silence and isn't told.
   **Answer (owner, 2026-12-23):** yes.
2. **If WhatsApp won't keep a video call answered as voice.** If the plan's check finds WhatsApp drops or refuses a
   video call answered with the camera off, ring it as **"Incoming video call · answer on your phone"** with no
   Answer button (as for group calls), and log it, until item 26? Recommendation: yes, so the phone still rings and
   nothing breaks.
   **Answer (owner, 2026-12-23):** yes.
3. **A "Return to call" bar.** While a call is up and you're elsewhere in ZapFast, show a bar at the top of every
   screen, "Return to call · 2:14", that brings the call back? Recommendation: yes; Android's chip and the
   notification also do it, but the bar is one tap inside the app.
   **Answer (owner, 2026-12-23):** yes.
4. **Calls from locked chats.** Item 23 asks that a locked chat's name stays hidden. Ring as "Locked chat" with a lock
   icon (on the notification, the ringing screen and the call screen), keep its calls out of the Calls list, and post
   its missed calls as "Missed call · Locked chat" opening the Locked chats folder? Recommendation: yes; it matches
   item 16 and 23's rule for notifications.
   **Answer (owner, 2026-12-23):** yes.
5. **Who can call you.** WhatsApp's Calls privacy (Everyone or My contacts, which the core can read and write) was
   left to this item by item 23. Add it as a row on item 23's Privacy screen, read and written as its other rows are?
   Recommendation: yes; it belongs with the other privacy settings, and item 23's thread adds it to its spec.
   **Answer (owner, 2026-12-23):** yes.
6. **EGM review.** Run the EGM review on this spec before you accept it (installed for this session only)?
   Recommendation: run it, since calls reach real people and the fork's call engine changes.
   **Answer (owner, 2026-12-23):** yes.

## Revisions

- 2026-12-23: the owner's six answers recorded ("proceed with your suggestions"; yes to each recommendation,
  including the EGM review).
