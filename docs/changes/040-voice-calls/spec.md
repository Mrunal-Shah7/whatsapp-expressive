# Spec: voice calls

**Status:** Accepted (owner, 2026-12-24)
**EGM review:** spec 2026-12-24: 1 blocker, 42 major, 59 nit; 81 fixed, 0 contested, 21 escalated, 0 declined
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
[10 Platform](../../system-review/10-platform.md),
[04 Media, voice and expressions](../../system-review/04-media-voice-and-expressions.md),
[09 Settings, privacy and security](../../system-review/09-settings-privacy-and-security.md)

<!-- Status becomes: Accepted (owner, YYYY-MM-DD) | Superseded by change NNN.
     EGM review becomes the result line written by the egm-gate skill, or: skipped (role, YYYY-MM-DD): reason.
     It must be one of those two before the status is Accepted.
     Behaviour as a user or caller sees it. How to build it belongs in plan.md. -->

## Summary

Today every WhatsApp call has to be picked up on the primary phone; this spec lets ZapFast place, ring for and answer
1:1 voice calls on this device. An incoming call rings as an Android call, over the lock screen, with Answer, Decline
and decline-with-a-message; in the call, the call screen has mute, the audio route and End, and Android's own call
handling routes the sound, holds the call for a mobile call and turns the screen off at the ear. Calls ZapFast does
not ring here ring on the primary phone instead, and the Calls tab lists calls with All and Missed filters, a
missed-call notification and a badge.

## Words used here

- **From [spec 019](../019-media-receive/spec.md#words-used-here) and [spec 036](../036-contacts-and-new-chat/spec.md#words-used-here):**
  the owner, the core, the fork, the bridge, the fake core, the primary phone, this device, connected, a person's
  name (the F-CON-1 rule) and their first name, the test contact chat, design words, numbering, step 3a and step 3b.
- **The core and ZapFast desktop:** ZapFast began as a desktop WhatsApp client; its Rust engine, forked for Android,
  is the core. The core builds with the `core` feature on Android and the `desktop` feature for the desktop app;
  **the end words are ZapFast desktop's** means the desktop app's words are reused.
- **The two phones:** the owner's OnePlus Nord CE 4 and Moto Edge 40 Neo, the phones the hands-on checks run on.
- **Items, changes and specs:** an item is a line of the [build order](../../README.md#build-order); its documents
  live in a numbered change folder. The ones named here: item 14 voice notes ([spec 029](../029-voice-notes/spec.md)),
  item 16 message notifications ([spec 031](../031-message-notifications/spec.md)), item 21 contacts and new chat
  ([spec 036](../036-contacts-and-new-chat/spec.md)), item 23 privacy and security
  ([change 038](../038-privacy-and-security/intent.md)), change 006 the connection service, spec 007 linking and
  unlinking, spec 018 sending; items 26 (video calls), 28 (settings) and 31 (group calls) come later.
- **Running:** the core runs while the connection service (change 006) runs, whether or not a ZapFast screen is open.
  **The core is not running** after the owner stops ZapFast, after Android stops it, or before it is first started.
- **A call:** one 1:1 WhatsApp voice call, from the first ring or the first tap of a call button to its end. **The
  live call** is the one call ZapFast is in or ringing for; the core allows one at a time.
- **The call's phase:** where the core says the live call is: placing (ZapFast is sending the offer), dialing (the
  offer is sent), ringing (the other person's phone rings), incoming (it rings here), accepted (the owner answered and
  the sound is coming up), connecting, active (both sides hear each other), ended or failed.
- **The outcome:** how a call ended, as the core reports it and the call log stores it: answered, answered on another
  device, missed, declined, declined on another device, busy, failed, no answer, connection lost (the end words for
  each are under "How it ends").
- **The call log:** the core's list of call entries, newest first, at most 500 (it reads them from the call messages
  it keeps, its own and the ones the primary phone syncs). **The Calls list** is the Calls tab's view of it (below).
- **An Android call:** a call Android's own call handling (Telecom, self-managed) knows about, so it gets the ongoing
  call chip in the status bar, audio routes and its place beside mobile calls. **A mobile call** is a call on the
  phone's SIM.
- **The route:** where the call's sound goes: the earpiece ("Phone"), the speaker, a Bluetooth headset or a wired
  headset.
- **The call screen:** VoiceCall (DESIGN §11). **The ringing screen:** IncomingCall (DESIGN §11), over the lock screen
  or inside ZapFast.
- **The quick replies:** the four preset messages and "Write your own" of decline-with-a-message (intent question 5).
- **The ringing notification** is the notification for a call ringing here; **the ongoing call notification** is the
  one for the live call once it is placed or answered; **the phone-only notice** is the quiet notification for a call
  that rings on the primary phone only.
- **Rings on the phone only:** ZapFast does not ring and sends nothing to WhatsApp, so the primary phone and other
  devices keep ringing; ZapFast posts the phone-only notice and logs the call (below).
- **The "You" chat:** the owner's chat with their own number.
- **A privacy id:** WhatsApp's hidden id for someone whose number it does not show (spec 036).
- **Badge:** the nav bar's Calls badge, unless said to be the launcher's.
- **A locked chat:** a chat locked on the primary phone or with item 23's Lock chat.
- **Spec question N** is a question in this spec's "Questions for the owner"; **intent question N** is one in
  [the intent](intent.md).

## Decisions taken from the intent

- Android owns the microphone and speaker; the fork gets the audio frame seam (`CallAudioIo`, TRD §4) so the phone's
  voice-call path, with its echo cancelling, noise suppression and gain control, carries the call (intent question 1).
- When the official WhatsApp app is on this phone, a separate one-time sheet asks which app rings; ZapFast stores no
  choice, the owner's Android notification settings hold it (intent question 2).
- An incoming video call rings on the phone only until item 26 (intent question 3, changed by the owner on
  2026-12-24, spec question 9; see the revisions).
- A group call shows a quiet notification to answer on the phone, until item 31 (intent question 4).
- Decline with a message declines the call, then sends an ordinary text to that chat (intent question 5).
- Deleting from the Calls list removes the row on ZapFast only (intent question 6), matched by chat, time and
  direction (spec question 10).
- Video buttons are hidden until item 26; a past video call's row calls back with voice (intent question 7).
- The Calls badge counts missed calls since the Calls tab was last opened (intent question 8).
- The microphone is asked for at the first call, shared with item 14's voice notes; a card on the Calls tab appears
  when full-screen notifications are off; onboarding is unchanged (intent question 9).
- Hands-on runs call only the test contact chat named for the run, as AC-27 lists (intent question 10).

## Slices

The plan orders the build by its part 1 (bridge, data and service) and part 2 (screens); within those, these slices
say what can ship together, each working without the next.

- **Slice A, placing a call:** the call service, the Ongoing calls channel and the ongoing call notification, the
  Android call, the audio, the call screen, routes, the ear, leaving the screen, mobile calls, the call button in the
  conversation and contact info. Needs the fork change.
- **Slice B, ringing:** the Incoming calls channel, the ringing notification, the ringing screen, answer, decline,
  the quick replies, answered or declined elsewhere, calls that ring on the phone only, locked chats' ringing, which
  app rings. Needs the fork change.
- **Slice C, the Calls tab:** the Calls list, filters, delete from the list, New call, the full-screen card, the
  locked-chat rule for the list; the call buttons on its rows and in New call arrive with slice A. Runs on today's
  core.
- **Slice D, missed calls:** the Missed calls channel and its notification, and the badge.

## What will change

### The call service (slice A)

- **One live call at a time,** as the core allows. While one is up, every call button stays tappable and shows the
  snackbar **"You're already on a call"**, placing nothing. This is the one place the rule is stated; other sections
  refer to it.
- **Each call is an Android call** from its first ring or first tap to its end, so Android shows the ongoing call
  chip, routes the sound, and handles call waiting and hold between ZapFast calls and mobile calls (F-CAL-4).
- **A call keeps ZapFast running** while it lasts, with the ongoing call notification (below), whether or not the
  connection service's notification (change 006) is showing. The connection service's own notification and lifecycle
  do not change.
- **Not connected:** a call button tapped while ZapFast is not connected shows a snackbar **"Connect to WhatsApp to
  make a call"** and places nothing. A call that loses the connection ends as the core says (connection lost).
- **The core's own refusals** (blocked, not connected, a call up, not 1:1) are the source of these words: the app
  maps each to its snackbar and does not show the core's own error text as well.
- **Unlinked** (spec 007's unlink, by the owner or the primary phone): a live call ends, and every call notification
  and screen closes.

### Placing a call (slice A, F-CAL-2)

- **Where:** a voice call button (`call`, spoken "Voice call") on the conversation's top bar of a 1:1 chat, before
  the overflow (step 3a's top bar); in contact info's action group after Message and Search, as **Voice** (`call`)
  (item 21 reserved the slot); on each 1:1 row of the Calls list; and on each row of New call. Groups, the "You" chat,
  broadcasts and channels have none.
- **A blocked person:** their conversation and contact info show the button; a tap shows the snackbar **"Unblock
  {first name} to call them"** and places nothing. This is the one place the rule is stated.
- **A tap** opens the call screen at once with **"Calling…"**, then **"Ringing…"** once the other person's phone
  rings, **"Connecting…"** once they answer, and the timer once the call is active.
- **The microphone** is asked for on the first call if not granted (intent question 9). If refused, the call is not
  placed and a snackbar reads **"Allow the microphone to make calls"** with **"Settings"**, which opens ZapFast's app
  settings.
- **End before it connects:** End at any point before active cancels the call, also while the offer is still being
  sent; the other person's phone stops ringing. The screen closes at once.
- **How it ends** (shown on the call screen for 2 seconds, then it closes; the end words are ZapFast desktop's):

  | Outcome | End words |
  |---|---|
  | answered (ended by either side) | "Call ended" |
  | no answer, missed | "No answer" |
  | busy | "Busy" |
  | declined | "Declined" |
  | answered on another device | "Answered on another device" |
  | declined on another device | "Declined on another device" |
  | failed (never active) | "Couldn't connect" |
  | connection lost while active | "Connection lost" |

- **The other person has blocked the owner, or the number is not on WhatsApp:** WhatsApp does not say so; the call
  ends with the outcome the core reports, usually "No answer" or "Couldn't connect".

### The call screen (slice A, F-CAL-5; DESIGN VoiceCall)

The layout, colours, shapes and motion are DESIGN §11 VoiceCall's; this spec lists only what it decides or leaves out.

- **Top row:** **minimize** (`keyboard_arrow_down`, spoken "Back to ZapFast"), which leaves the call screen (below);
  **"End-to-end encrypted"** with `lock`. DESIGN's add-person button is left out until item 31.
- **Hero:** the person's photo (item 21's photos) or initials. While the call is active it breathes with the other
  person's voice: it grows a little with their loudness, at most 6 %, and settles when they are quiet. The app works
  out the loudness from the frames it plays.
- **Name** cut with "…" on one line (two lines at 200 % text).
- **State line** with tabular numbers: "Calling…" while placing and dialing, "Ringing…", "Connecting…" while
  accepted and connecting, then the timer ("0:07", "12:34", "1:02:03"), **"On hold"** in place of the timer while
  held (the timer keeps counting and shows again on resume), then the end words.
- **Route chip:** the current route, as "Phone", "Speaker", the headset's name, or "Wired headset", with its icon.
- **Notes under the chip,** one at a time, in `bodyMedium`:
  - muted: **"You're muted"**;
  - the core says no sound is arriving from the other person: **"No sound is arriving from {first name}"**; it says
    sound arrives but cannot be played: **"{first name}'s audio isn't getting through"**. Each goes when the core
    says the sound is back;
  - the other person asks to turn the call into a video call: **"{first name} wants to switch to video. Video calls
    aren't in ZapFast yet."** It goes when they stop asking;
- **Controls** (DESIGN §6 "Call controls"): **Mute** (`mic`, spoken "Mute"; when muted `mic_off`, spoken "Unmute")
  and **the route button** in a connected group; under it the **End** pill (`call_end`, spoken "End call"). DESIGN's
  camera and more buttons are left out until item 26 (intent question 7).
- **The route button:** with only the earpiece and the speaker available, it switches between them (`volume_up`,
  "Speaker", active on `primaryContainer` when on). With a headset too, it opens a sheet **"Audio"** listing each
  route Android offers ("Phone", "Speaker", each Bluetooth headset by name, "Wired headset") with the current one
  ticked; a tap switches and closes the sheet.
- **Reduced motion:** the background does not turn and the hero does not breathe.
- **The screen stays on** while the call screen shows, except at the ear (below).

### Audio and routes (slice A, F-CAL-4; intent question 1)

- **The sound goes through the phone's voice-call path:** the phone's echo cancelling, noise suppression and gain
  control are used where the phone has them. For each route, the app turns the core's own echo cancelling off when
  Android reports the phone's own on that route (TRD §7.10's automatic rule) and on otherwise; the core's noise
  suppression and gain control are off whenever the phone's are on, and its high-pass filter stays on. The echo check
  (TR-6, AC-21) on the two phones confirms the rule or records one override for a route where the phone's own proves
  poor.
- **Starting route:** a connected Bluetooth or wired headset if there is one, else the earpiece. A headset connected
  during the call takes the sound; one removed gives it back to the earpiece (Android's own rule).
- **A route Android cannot use** (a headset that drops) falls back as Android decides; the route chip follows.
- **Volume** keys set the call volume during a call.
- **Other sound:** a call takes the sound for voice communication: a voice note or audio file playing pauses and does
  not resume (item 14's rule); a voice note being recorded pauses, locked in the panel (item 14's AC-14); other apps'
  sound pauses or ducks as Android decides. A voice note cannot be started during a call.
- **Nothing is recorded or kept:** call audio is never stored, logged or written to a file.

### At the ear (slice A, F-CAL-7)

- **On the earpiece,** holding the phone to the ear (the proximity sensor reads near) turns the screen off and
  touches do nothing; taking it away turns the screen on. On the speaker or a headset the sensor is not used. This is
  the same handling item 14 uses for voice notes; whichever item is built first writes it.

### Leaving the call screen (slice A)

- **Minimize, system back or Home** leave the call screen; the call goes on.
- **The Ongoing calls channel** (spec question 12; "Ongoing calls", id `ongoing_calls`): low importance, no
  sound, kept on; the which-app sheet never asks to turn it off. The phone-call foreground service's notification
  is on it.
- **The ongoing call notification** (Android's call style, on the Ongoing calls channel while the call is up): the
  person's name and photo, **"Ongoing voice call"** with the running time (or "Calling…" before it is
  active), and **"Hang up"**. A tap brings the call screen back. It goes when the call ends.
- **Android's ongoing call chip** in the status bar shows while the call lasts; a tap brings the call screen back.
- **Inside ZapFast,** a bar at the top of every screen except the call screen and the ringing screen (spec question
  3), in a slot of the app shell step 3b owns, reads **"Return to call · 2:14"** (or "Return
  to call" before it is active) on `primaryContainer`; a tap brings the call screen back.
- **App lock** (item 23): the call screen and the ringing screen show without unlocking ZapFast; going from them to
  any other ZapFast screen asks for app lock as opening ZapFast does.

### Mobile calls (slice A, F-CAL-4)

- **A mobile call arrives during a ZapFast call:** Android shows it with its own call waiting. Answering it holds the
  ZapFast call (spec question 1): ZapFast tells the core to mute (spec question 7), so the other person sees the
  owner as muted and the core keeps sending silence so the call stays up; ZapFast stops playing the other person's
  sound; the call screen's state line and the ongoing call notification read **"On hold"**. When the mobile call ends, the ZapFast call
  resumes with the owner's own mute as it was before the hold. Declining the mobile call changes nothing. The
  ZapFast call is marked holdable, so Android holds it instead of ending it.
- **A ZapFast call arrives during a mobile call:** it rings as call waiting (a short tone, the ringing notification
  and the ringing screen, no ringtone). Decline declines the ZapFast call. Answer answers it, and Android either holds
  the mobile call or ends it, depending on the phone (assumption, checked on both phones by AC-9: where Android ends
  the mobile call, the ringing screen says **"Answering ends your mobile call"** above Answer).

### Ringing (slice B, F-CAL-3)

- **The Incoming calls channel** ("Incoming calls", id `incoming_calls`): high importance, the phone's default
  ringtone, vibration, shown on the lock screen. The owner can change its sound or turn it off in Android's settings.
- **An incoming call** posts the ringing notification (Android's call style for an incoming call): the person's name
  and photo, **"Incoming voice call"**, **Decline** and **Answer**. The ringtone and vibration follow the phone's
  ringer mode and Do Not Disturb as Android applies them to the Incoming calls channel.
- **The ringing screen** (DESIGN IncomingCall) shows at once over the lock screen when the phone is locked or the
  screen off (Android's full-screen notification), and as a full screen inside ZapFast when ZapFast is in front.
  When the owner is using another app, the ringing notification shows on top as a heads-up instead, and a tap on it
  opens the ringing screen.
- **The ringing screen** is DESIGN §11 IncomingCall: the chip **"ZapFast · voice call"**, the person's photo or
  initials, the name, **"Incoming voice call"**, the quick-reply chips (below), **Decline** and **Answer**. Reduced
  motion stops the halo and the breathing.
- **It stops ringing** when the owner answers or declines, when the caller gives up, when the call is answered or
  declined on another device, or when WhatsApp ends it; if the core hears none of these, after 2 minutes (the core's
  limit). A call that stops ringing unanswered here is missed (slice D), except when answered or declined elsewhere.
- **A second call while one is up** rings on the phone only (below); nothing is refused.

### Answer and decline (slice B)

- **Answer** (on the notification or the ringing screen) asks for the microphone first if not granted; once granted
  the call is answered and the call screen opens with "Connecting…", then the timer. If refused, it keeps ringing and
  the ringing screen reads **"Allow the microphone to answer calls"**; Decline still works.
- **Decline** refuses the call: the caller sees it declined, the other devices stop ringing (WhatsApp's own rule),
  and the call is logged as declined.
- **Over the lock screen,** answering does not need the phone unlocked; the call screen shows over the lock screen,
  and leaving it shows the lock screen.
- **A decline that fails** (WhatsApp refuses it, or the connection drops): the ringing screen keeps ringing until the
  call stops, and no quick reply is sent.

### Decline with a message (slice B, F-CAL-11; intent question 5)

- **The quick replies** on the ringing screen, as chips: **"Can't talk now. Call you later?"**, **"I'll call you
  right back."**, **"I'm on my way."**, **"Can't talk now. What's up?"**, and **"Write your own"** (`edit`).
- **Unlock first** (spec question 11): while the phone is locked or ZapFast's app lock is on, a tap on any quick
  reply asks for the phone's unlock (and app lock, if on) first, the call still ringing; once unlocked the reply goes
  on as below, and if the unlock is cancelled nothing is sent.
- **A preset chip** declines the call, then sends that text to the person's chat as an ordinary message from the owner
  (spec 018's sending). The ringing screen closes.
- **"Write your own"** opens a text field with **Send** on the ringing screen, the call still ringing; Send declines
  and sends the text; an empty field cannot be sent; back returns to the chips. If the call stops ringing while the
  owner types, the ringing screen stays open with the field and **Send**, and the state reads "Call ended"; sending
  it then only sends the message, also if the call was answered elsewhere. Back closes the screen.
- **A message that fails** shows in the conversation as any failed send does (spec 018's "Not sent"), and item 16's
  "Message not sent" notification posts if ZapFast is not in front.
- **Not on the ringing notification:** the quick replies are only on the ringing screen.

### Answered or declined elsewhere (slice B, F-CAL-8)

- **A call answered or declined on the primary phone or another linked device** stops ringing here: the ringing
  notification and the ringing screen go, and the call is logged as answered or declined on another device. It is
  not a missed call.
- **If the call screen is open** when it happens (a race between two devices), it shows **"Answered on another
  device"** or **"Declined on another device"** for 2 seconds and closes.

### Calls that ring on the phone only (slice B; intent questions 3, 4 and 7; spec questions 8, 9 and 12)

- **One rule:** a call ZapFast does not ring here rings on the phone only. ZapFast sends nothing to WhatsApp, so the
  primary phone and other devices keep ringing, takes no call slot, posts the phone-only notice and logs the call.
- **It applies to:**
  - a group call, until item 31;
  - an incoming video call, until item 26;
  - a second call while a call is up;
  - any call while the Incoming calls channel is off (the which-app sheet's "WhatsApp" choice);
  - an offer WhatsApp sends for a caller the owner's "Silence unknown callers" setting silences (assumption, checked
    in the plan: whether such offers reach linked devices at all; see Risks).
- **The phone-only notice** (on the Ongoing calls channel, no sound): the person's or group's name and one of
  **"Incoming voice call · answer on your phone"**, **"Incoming video call · answer on your phone"**, **"Group voice
  call · answer on your phone"** or **"Group video call · answer on your phone"**. It has no Answer button and
  goes when the call ends. With the Ongoing calls channel blocked too, nothing shows and the call is only logged.
- **Its outcome:** logged as the primary phone reports it; a phone-only call nobody answers is missed (slice D), as
  any missed call.
- **Placing a video call** is not offered anywhere; a past video call's call button places a voice call.

### Calls from locked chats (slice B; spec question 4)

- **Ringing (slice B):** a call from a locked chat shows **"Locked chat"** in place of the name and the `lock` icon in
  place of the photo or initials, on the ringing notification, the ringing screen, the call screen, the ongoing call
  notification and the phone-only notice. The quick replies are offered, behind the unlock above.
- **The Calls list (slice C):** its rows are left out, as item 23 keeps locked chats out of search.
- **Missed calls (slice D):** its missed call posts **"Missed call"** with **"Locked chat"** and no actions, and a tap
  opens item 23's Locked chats folder after authentication. It does not count in the badge.

### Which app rings (slice B, F-NOT-11; intent question 2)

- **When the official app is installed** and ZapFast is linked, the first time the chat list opens after item 16's
  sheet was answered or closed (or, if item 16 never asked, the first time after this change), this sheet shows. It
  uses item 16's sheet and its once-rule:
  - Title **"Which app should ring for calls?"**; text **"WhatsApp is also on this phone. If both ring, you'll hear
    each call twice."**
  - **ZapFast:** **"Turn off WhatsApp's call notifications so only ZapFast rings."** with **Open WhatsApp settings**,
    which opens Android's notification settings for the official app.
  - **WhatsApp:** **"Turn off ZapFast's Incoming calls channel so only WhatsApp rings."** with **Open ZapFast
    settings**, which opens Android's notification settings for ZapFast.
  - **Not now** closes it and counts as the one ask.
- **Item 28's** Settings › Notifications will show the same choice.
- **With the Incoming calls channel off,** an incoming call rings on the phone only (above). Placing calls still
  works, with the ongoing call notification on its own channel.

### The Calls tab (slice C, F-CAL-1, F-CAL-13; DESIGN Calls)

- **Title row** "Calls" in `screenTitle` (step 3b's title bar), with the connected filter group **All | Missed**
  under it.
- **What the list is:** the call log, minus locked chats' calls, minus deleted rows. The app loads the call log when
  the tab first needs it and again whenever the core reports new or removed messages (a call is logged as a message),
  also while the tab is closed, so the list and the badge stay current. Because the core returns at most the newest
  500 entries before these are left out, the list can show fewer than 500 rows.
- **Rows,** newest first, one row per call:
  - the avatar (photo or initials; a group's for a group call);
  - the name, by the F-CON-1 rule, in `error` when missed (a group call shows the group's name);
  - the direction icon: `call_received` (`tertiary`) for an incoming call answered, `call_made` (`primary`) for one
    the owner placed, `call_missed` (`error`) for a missed one; an incoming call the owner declined, and one answered
    or declined on another device, use `call_received`;
  - the time and length: **"Today, 09:15 · 12 min"**, **"Yesterday, 21:02 · 45 sec"**, **"Mon, 14:30"**, **"12 Dec,
    10:00"**, **"12 Dec 2025, 10:00"** for an earlier year, in the phone's 12- or 24-hour setting; the length only for
    answered calls: under a minute in seconds, from a minute in whole minutes rounded down, from an hour as
    "1 hr 5 min";
  - for a video call, "Video" before the time ("Video · Today, 09:15").
  - the trailing tonal call button (`call`, spoken "Call {name}") on 1:1 rows, which calls back with voice. Group
    rows have none.
- **A tap on a row** opens the person's contact info (item 21), or the group's conversation for a group row.
- **Missed filter:** missed calls only (not declined, not answered elsewhere). **All** is the default each time the
  tab opens.
- **Empty:** All: **"No calls yet"** with **"Calls you make and get here or on your phone show up here."**; Missed:
  **"No missed calls"**.
- **Live:** on each reload, a new call, a name or photo change and a call logged from the primary phone appear in
  place without moving the scroll position more than the new row needs.
- **Locked chats** are left out (above).

### Delete from the list (slice C, F-CAL-1; intent question 6)

- **A long-press on a row** asks **"Delete this call from the list?"** with **"Removes it from this list on ZapFast
  only. It stays in the chat and on your phone."**, **Cancel** and **Delete**.
- **Delete** removes the row from the Calls list on this device; it is not sent to WhatsApp. The call row in the
  conversation and the chat list's preview stay.
- **How a deletion is kept** (spec question 10): by the call's chat, time and direction, not by its message, because
  the primary phone's copy of a call replaces ZapFast's own entry under another id once it syncs; any entry for the
  same chat and direction within the core's twin window (2 minutes) of a deleted one stays deleted. A deleted call
  never comes back to the list, also after a restart. The deletions are cleared on unlink, so after linking again
  the list shows every call the core has.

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
  launcher badge.
- **A call missed here** (it rang here live, or rang on the phone only while ZapFast was connected, and no device
  answered or declined it) posts one notification per chat:
  the person's name and photo, **"Missed voice call"** (or "Missed video call"), or **"3 missed calls"** for more
  than one, with the time of the last; actions **"Call back"**, which places a voice call, and **"Message"**, which
  opens the chat. A tap opens the Calls tab.
- **It goes** when the Calls tab or that chat is opened, when Call back is tapped, when a call with that person is
  answered or placed, and on unlink.
- **Only live calls post:** a missed call learnt later, from the primary phone's history or while ZapFast was not
  running, posts nothing (item 16's live-only rule); it is in the Calls list and counts in the badge.
- **The badge** on the nav bar's Calls item (DESIGN Chats, `error`) counts the Calls list's missed calls (so not
  locked chats' or deleted ones) whose time is after the Calls tab was last opened and after linking; "99+" over 99.
  Opening the Calls tab clears it. No badge at 0.

### Permissions

- **The microphone** (shared with item 14), **managing its own calls** through Android's call handling, **a phone
  call foreground service** (and its microphone type once answered), **full-screen notifications**, and **keeping the
  screen off at the ear**. Notifications are item 16's. No contacts, phone-state or Bluetooth permission.
- **Assumption:** Android's call handling names Bluetooth headsets for the route sheet without the nearby-devices
  permission; if the plan's check finds it does not, the sheet shows "Bluetooth" instead of each name (see Risks).
- **Assumption:** the phone-call foreground service can take its microphone type when a call is answered from the
  notification with ZapFast in the background (TRD §7.10's check at M6); the plan checks it on Android 14.

### Accessibility

- Every button reads its spoken label as listed; Answer and Decline are buttons, not swipes.
- TalkBack announces each state line change as its words ("Calling", "Ringing", "Connecting", "Call started", "On
  hold", and each end word) and the notes; the timer is read when focused, not announced each second.
- The route sheet is a list of radio items. The Calls list rows read "{name}, missed call, today 09:15" (direction
  and state in words, not only by colour).
- Haptics (DESIGN §7): `CONFIRM` on Answer and End, `TOGGLE` on Mute and the speaker switch.

### Bridge (module 10)

What a caller sees; the plan says how.

- **Commands:** place a voice call to a chat; cancel a call still being placed; answer; decline; hang up; mute and
  unmute (the hold uses these); load the call log; whether this device rings (off while the Incoming calls channel is
  off); and the audio frame exchange below.
- **Events:** the live call (phase, direction, video, when it became active, muted, the video request, the outcome,
  the peer's audio state, whether it is a group call), a call that rings on the phone only and its end, the call log
  (each entry's chat, direction, video, outcome, time, length and whether it is a group call), and new or removed
  messages, on which the app reloads the call log.
- **Not used on Android:** the core's microphone, speaker and camera choice commands and its device list; Android's
  call handling chooses routes.
- **Delete from the list** is kept by the app, not the core.
- **The core's refusal errors** for a call it will not place are mapped to the snackbars above and not shown as an
  error too.
- The fake core does each of these, including every phase and outcome, the elsewhere outcomes, the peer's audio
  states, phone-only calls, cancel while placing, refusals and not connected.

### The fork change (module 10; intent question 1)

Two fork pull requests. The engine part touches only the core's call engine and call audio files and can go in on
its own; the command part touches the command lists that items 13 to 21's fork changes also touch, so it is rebased
on theirs and goes in after them.

1. **The audio seam** (`CallAudioIo`, TRD §4), engine part. Its contract:
   - the app and the core exchange the engine's own frames, 960 samples of 16 kHz mono (60 ms); the app converts to
     and from Android's rates, so the core's mute gate and echo cancelling work on whole frames as they do today;
   - mute keeps working through the core: muted frames are zeroed by the core and the other person is told;
   - with the core's echo cancelling on, the app hands back each played frame with its play-out time, so the
     canceller has the same reference it has from a desktop speaker;
   - in the `core` build the core opens no audio or camera device at any point: not when placing, not when ringing,
     not in its 5-second check for lost devices, and the check that refuses a call with no microphone or speaker is
     left to the app;
   - the app tells the core, per route, whether the phone's echo cancelling, noise suppression and gain control are
     on, and the core turns its own off to match (its high-pass filter stays on).
   Desktop behaviour is unchanged.
2. **Calls that ring on the phone only** (spec question 8), command part: the core's phone-only path, today used for
   group calls, also takes a 1:1 offer when this device does not ring (the bridge's "whether this device rings"
   switch off), when a call is already up (in place of today's reject), and for a video offer until item 26. Group
   calls go this way too, through the core's group-call switch, off in the `core` build until item 31.
3. **No call ids in logs:** the bridge's log scrubber also masks call ids, so release logs carry no id (AC-28).

## What will not change

- **The call rows in the conversation** and the "Missed voice call" line on the chat list, as items 7 and 9 built
  them.
- **The connection service** (change 006): its notification and lifecycle.
- **Video calls** (F-CAL-6, the camera and flip buttons, picture-in-picture): item 26. **Group calls** (F-CAL-9),
  call links and the add-person button: item 31.
- **Call details screen** (WhatsApp's per-call page): not offered; a row opens contact info.
- **Merging repeated calls** from one person into one row: not done; one row per call.
- **Who can call the owner** (the account's Calls privacy, which the core has, with WhatsApp's two choices
  **Everyone** and **Silence unknown callers**): item 23's spec adds it as a row on its Privacy screen (spec
  questions 5 and 13), not on the Calls tab.
- **Ringtone choice in ZapFast:** Android's channel settings only; item 28 links to them.
- **Onboarding:** no new step (intent question 9).
- **Other people's data:** nothing about a call beyond what the core keeps is stored; call audio is never kept.

## Rules and edge cases

- **Two taps** on a call button place one call; two taps on Answer answer once; Answer and Decline together: the
  first wins.
- **A call button tapped while a call is up,** or a call arriving while one is up: see "One live call at a time" and
  "Calls that ring on the phone only".
- **The other person calls back while ZapFast is still showing "Call ended":** the ringing screen replaces the call
  screen.
- **The core is not running** when a call arrives: nothing rings here (the phone rings); the call shows in the Calls
  list once the core runs and catches up. While the connection service runs, the core is running whether or not a
  ZapFast screen is open (change 006).
- **Battery saver or Doze:** a call rings only if the connection is up, as messages arrive (change 006).
- **A very long name** is cut as the call screen says; the notification lets Android cut it.
- **A person with no name** shows their number, or "Unknown" for someone with only a privacy id (F-CON-1).
- **A call from someone not saved** rings with their name by the F-CON-1 rule ("~Ada" or the number).
- **A blocked person** cannot call the owner (WhatsApp's rule); calling them: see "A blocked person" above.
- **Rotation and folding:** the call screen and ringing screen keep their state; they are laid out for portrait and
  landscape.
- **Logs:** each call action logs its kind, phase and outcome only: no id (call ids included), name, number,
  quick-reply text or audio (PRD F-SEC-8). Fixtures and screenshots use DESIGN §12 sample data.

## Alternatives considered

- **Keep the core's own audio** (the desktop audio library on Android): no fork change, but none of the phone's echo
  cancelling or routing; the other person hears themselves on the speaker (intent question 1).
- **End the ZapFast call when a mobile call is answered:** simpler, but a short mobile call drops a long WhatsApp
  call; the hold keeps it (spec question 1).
- **Answer a video call as voice, camera off** (the intent's first choice): the owner could take it here, but it
  needs a fork change that WhatsApp may not accept, for a gap until item 26; the owner chose the phone-only notice
  instead (spec question 9).
- **Refuse a second call while one is up** (the core's behaviour today): no fork change, but the refusal reaches every
  device, so the owner cannot take it on the primary phone either; ringing it on the phone only keeps it (spec
  question 8). Answering "busy" was not chosen, because WhatsApp may also stop the other devices ringing.
- **One Calls channel for ringing and the ongoing call:** fewer channels, but turning it off for the which-app choice
  also removed the ongoing call notification the foreground service needs (spec question 12).
- **Keep deletions by message id, or in the core:** simpler, but the primary phone's copy replaces ZapFast's entry
  under another id and the row would come back; a core filter would mean another fork change for a local list
  (spec question 10).
- **Quick replies without an unlock:** faster, but anyone holding the locked phone could send from the owner's account
  (spec question 11).
- **Quick replies on the ringing notification:** Android's call-style notification has room for Answer and Decline
  only.
- **Show locked chats' calls by name:** a locked chat's name would show over the lock screen and in the list, which
  is what locking it is meant to stop (spec question 4; [item 23's intent](../038-privacy-and-security/intent.md)).
- **A per-call details screen:** contact info already shows the person and the chat.
- **A which-app sheet joined with item 16's:** one sheet fewer, but the owner chose a separate one (intent question 2).
- **The badge counting every missed call not yet seen in the list:** needs a per-row seen mark; "since last opened"
  is what the owner chose (intent question 8).

## Risks and limits

- **A call reaches a real person** and every linked device; declining with a message sends a real message. Hands-on
  runs only with the test contact chat (AC-27).
- **Echo** differs per phone and route (TR-6). Limited by the automatic rule per route and the echo check on both
  phones (AC-21), with the core's echo cancelling kept as the fallback. Latency is not limited beyond what Android's
  voice-call path gives; accepted.
- **The audio seam is new code in the fork's call engine.** Limited by its stated contract, by keeping desktop
  behaviour unchanged (checked by the upstream tests under the `desktop` feature), and by AC-26's check that the
  `core` build opens no device.
- **A long hold** may end the call if WhatsApp drops a muted call; the core keeps sending silence. Checked by AC-9's
  five-minute hold.
- **Answering a ZapFast call during a mobile call** may end the mobile call on some phones; checked on both phones
  (AC-9), and the ringing screen warns where it does.
- **Silenced unknown callers** may never reach this device; then they show only once the primary phone's log syncs.
  Accepted.
- **Missed calls while ZapFast's connection was down** only reach the list later; the primary phone still rings.
  Accepted, no mitigation.
- **Bluetooth names** may need the nearby-devices permission; the route sheet then says "Bluetooth" (checked in the
  plan).
- **Full-screen notifications off** means no ringing screen over the lock screen; the Calls tab card says so.
- **Android's call handling differs per phone maker;** the OnePlus and the Moto are checked by hand (AC-8, AC-9,
  AC-21).

## Acceptance criteria

| ID | When | Then | Checked by |
|---|---|---|---|
| AC-1 | Tap the call button in a 1:1 conversation, contact info, a Calls row, New call; in a group, the "You" chat, a blocked chat | The call screen opens with "Calling…"; no button for groups and the "You" chat; the unblock snackbar for a blocked chat | UI test on the fake core |
| AC-2 | Each phase and outcome of a placed call; End before active, also while the offer is being sent; unlink during a call | The state words and the end words table; the screen closes 2 s after the end; cancel stops the other phone ringing; unlink ends the call and closes every call screen and notification | View model tests on the fake core |
| AC-3 | A call button with the microphone not granted, granted, refused; not connected; a call already up; a blocked person; two quick taps | Asked once; placed; "Allow the microphone to make calls" with Settings; "Connect to WhatsApp to make a call"; "You're already on a call"; "Unblock {first name} to call them"; one call placed; no core error shown as well | UI test on the fake core |
| AC-4 | The call screen while active: muted, no sound arriving ("silent"), sound not playing ("stalled"), a video request, held; rotation | The notes listed, one at a time; "On hold" on the state line; the hero breathes with the loudness measured from the played frames; reduced motion stops the background and the breathing; state kept on rotation; the screen stays on | Screenshot tests light and dark, 200 % text, right to left; view model test |
| AC-5 | Mute and unmute | The core is told; the button and "You're muted" follow | View model test on the fake core |
| AC-6 | Routes with earpiece and speaker only; with a Bluetooth and a wired headset; a headset connected and removed mid-call; volume keys; a voice note playing or recording when a call starts | The speaker toggle; the "Audio" sheet with each route and the current one ticked; the chip follows Android's route; the call volume changes; playback pauses, recording pauses locked | Unit test of the route rules; view model test; hands-on |
| AC-7 | Minimize, back and Home during a call; tap the ongoing notification, the status bar chip, the return bar; Hang up on the notification | The call goes on; each brings the call screen back; Hang up ends the call | UI test; hands-on |
| AC-8 | The phone at the ear on the earpiece, on the speaker, on a headset | Screen off and touches ignored only on the earpiece | Hands-on on both phones |
| AC-9 | A mobile call arrives during a ZapFast call and is answered, held for 5 minutes, then ends; declined; the owner muted before the hold; a ZapFast call during a mobile call, answered | "On hold", the other person sees the owner muted, the call stays up and resumes with the owner's own mute as before; declining changes nothing; call waiting, and the mobile call held or, on a phone that ends it, the warning shown | Hands-on on both phones; view model test of the mute restore |
| AC-10 | An incoming call with the phone locked, the screen off, ZapFast in front, another app in front | Ringing screen over the lock screen; full screen inside ZapFast; heads-up notification whose tap opens the ringing screen | Hands-on; UI test of the ringing screen |
| AC-11 | Answer and Decline from the ringing notification and the ringing screen; microphone not granted, refused; two taps on Answer; Answer and Decline together; a decline that fails; a call-back while "Call ended" shows | Answered with "Connecting…" then the timer; declined and logged; asked first; "Allow the microphone to answer calls" and still ringing; one answer; the first tap wins; still ringing and no quick reply sent; the ringing screen replaces the call screen | UI test on the fake core |
| AC-12 | Each preset quick reply and Write your own, with the phone unlocked, locked, app lock on, the unlock cancelled; Write your own with text, empty, then the call stops ringing while typing; the send fails | Unlock asked first when locked; nothing sent if cancelled; declined then the text sent to that chat; Send disabled when empty; the screen stays with the field and the text is sent alone; "Not sent" in the chat, and the notification when ZapFast is not in front | View model tests on the fake core |
| AC-13 | The caller gives up; answered and declined on another device, while ringing and with the call screen open; no word for 2 minutes | Ringing stops; elsewhere outcomes logged, not missed; the two "another device" words; missed after 2 minutes | View model tests on the fake core |
| AC-14 | An incoming 1:1 video call; a past video call's call button | Rings on the phone only with "Incoming video call · answer on your phone", no Answer, nothing sent to WhatsApp; logged; a voice call placed | View model test on the fake core; Rust unit test |
| AC-15 | An incoming group voice and video call; a second call while one is up; a call with the Incoming calls channel off; a phone-only call nobody answers; the core not running | Each rings on the phone only: nothing sent to WhatsApp, no call slot taken, the live call unchanged, the phone-only notice with its words, gone at the call's end, logged; the unanswered one is missed; with the core not running nothing shows and the call appears once the core catches up | View model test on the fake core; Rust unit tests of the phone-only path |
| AC-16 | A call from a locked chat: ringing, answered, missed; the Calls list; the badge | "Locked chat" and the lock icon everywhere; left out of the list; "Missed call" with no actions opening the Locked chats folder; not counted in the badge | View model test on the fake core |
| AC-17 | The which-app sheet with the official app installed and not, before and after item 16's sheet; each choice; Not now; the Incoming calls channel off, then an incoming call and a placed call | Shown once at the right time, Not now counting as the ask; each button opens its settings; the incoming call rings on the phone only; the placed call works with its ongoing call notification | UI test; unit test of the once rule |
| AC-18 | The Calls list with 0, 1 and 500 entries; each outcome, direction and video; times today, yesterday, this week, this year, an earlier year, in 12- and 24-hour settings; lengths 45 s, 12 min 40 s, 65 min; new and removed messages while the tab is open and closed | Rows, icons, colours and words as listed; the empty words for All and Missed; Missed shows missed only; the list reloads and keeps its scroll position | View model tests; screenshot tests light and dark, 200 % text, right to left |
| AC-19 | Tap a 1:1 row, a group row, a row's call button; long-press and Delete, Cancel; the primary phone's copy replacing a deleted entry; restart; unlink and link again | Contact info; the group's chat; a voice call; the row gone on ZapFast only, still gone after the copy syncs and after restart; every call back after linking again | UI test on the fake core; unit test of the deletion match |
| AC-20 | New call with contacts, with none, searching; tap a row and a row's button | Item 21's list titled "New call" with the count; the empty words; a voice call placed | UI test on the fake core |
| AC-21 | The echo check (TR-6) on the OnePlus and the Moto: earpiece, speaker and Bluetooth, under the automatic rule, then with the core's echo cancelling forced on | The other side hears no echo of themselves under the rule; any route where it fails gets an override recorded; the core's canceller works through the seam | Hands-on checklist |
| AC-22 | Full-screen notifications allowed and not | No card; the card with its words and Allow opening the setting, gone once allowed; calls still ring as heads-up | UI test; hands-on on Android 14 or later |
| AC-23 | A call missed live; three from one person; a missed call learnt from history; Call back and Message; opening the Calls tab or the chat; answering a call with that person | The notification's words and actions; one per chat with the count; nothing posted for history; each removes it | View model tests on the fake core |
| AC-24 | Missed calls before and after the Calls tab is opened; after linking; 120 missed; a deleted missed call | The badge counts the list's missed calls after the last opening and after linking; cleared by opening the tab; "99+"; the deleted one not counted | View model test |
| AC-25 | The bridge on sample data | Every command reaches the core, cancel while placing included; each event maps, including every phase, outcome, the group flag and phone-only calls; 960-sample frames pass both ways with play-out times; muted frames reach the core as silence; `Debug` printing shows no id, name, number or audio | Rust unit tests in `zapfast-ffi` |
| AC-26 | The fork change under the `desktop` feature and the `core` feature | Desktop tests pass unchanged; with the seam, frames reach the engine and back and no audio or camera device is opened at any phase; the echo, noise and gain stages follow the app's per-route flags; 1:1 offers take the phone-only path when told not to ring, while busy and for video; group offers ring on the phone only | The fork's Rust tests |
| AC-27 | Hands-on on the owner's phone (intent question 10) | Only with the test contact chat, named for the run, the person told beforehand: place, ring, answer, decline, decline with a message, mute, routes, the ear, hold with a mobile call; answered and declined elsewhere with the primary phone; no other calls and no group call | Hands-on checklist |
| AC-28 | Logs during every call action | No id (call ids included), name, number, quick-reply text or audio | Unit tests of `toString`s and the scrubber; logcat on the phone |
| AC-29 | TalkBack on the call screen, the ringing screen, the route sheet and the Calls list; app lock on during a call and a ring; haptics; the return bar on each screen | Labels and announcements as listed; the screens show without unlocking; other screens ask for app lock; `CONFIRM` and `TOGGLE` as listed; the bar on every screen but the call and ringing screens | TalkBack check on the phone; UI test |

## Concerns

- **DESIGN VoiceCall** draws an add-person button, a camera button and a more button; this spec leaves them out until
  items 31 and 26 (intent question 7), and adds the notes under the route chip and the "On hold" state. **DESIGN
  IncomingCall** draws quick-reply chips "+ edit"; this spec names the four presets and "Write your own". **DESIGN
  Calls** draws a trailing call/video button; this spec shows the call button only. The plan updates DESIGN §11's
  lines to match.
- **PRD F-CAL-2** lists video calls; they come with item 26 (intent question 7, owner's yes). **F-CAL-4's** "hold"
  is a local hold built on the core's mute here (spec questions 1 and 7). **F-CAL-1's** long-press delete removes the
  row on ZapFast only (intent question 6). **F-CAL-8** credits "answered elsewhere" to the core's `PhoneOnlyCall`;
  in the core that event is the phone-only path, and answered or declined elsewhere arrive on `Call` as outcomes.
  The plan corrects the PRD.
- **TRD §7.10** says onboarding checks full-screen notifications; this spec uses the Calls tab card instead (intent
  question 9). It names `IncomingCallActivity`, `CallService` and `CallAudioEngine`; the plan keeps those names. The
  plan updates TRD §7.10's onboarding line.
- **Item 16** (spec 031) owns the notification code, the which-app sheet for messages, its once-rule and the
  live-only rule this spec follows; this spec adds the Incoming calls, Ongoing calls and Missed calls channels it
  left here and its own sheet after item 16's, built on item 16's sheet and once-rule.
- **Item 21** (spec 036) owns contact info and the contact list; this spec adds Voice to contact info's action group
  and reuses the list for New call.
- **Item 14** (spec 029) owns the proximity and earpiece handling for voice notes and the microphone request; whichever
  item is built first writes the shared parts. A call pauses item 14's playback and recording by its own rules.
- **Item 23** (change 038) asked this item to set the locked-chat rule (spec question 4) and left who can call to
  this item (spec questions 5 and 13: its Privacy screen gets a Calls row with **Everyone** and **Silence unknown
  callers**); its app lock lets calls ring and answer (its intent question 2), and this spec asks for unlock before
  a quick reply (spec question 11).
- **Core behaviour checked** against the fork's `android-core` branch at f3e6f0b (re-checked 2026-12-24 after the
  review):
  - the commands `StartCall` (which carries a cancel flag for a call still being placed), `AnswerCall`,
    `DeclineCall`, `HangupCall`, `SetCallMuted`, `LoadCallLog` and the events `Call`, `PhoneOnlyCall`, `CallLog`
    exist (`src/backend.rs`) and run in the `core` build; the outcomes are the core's `CallStatus`; the phases
    include `Accepted` (`src/calls.rs`);
  - `SetCallMuted` zeroes the engine's 960-sample frames (16 kHz, 60 ms) and tells the other person
    (`src/calls.rs`, `src/call_audio.rs`);
  - the core has no loudness value in its call update; the app measures it;
  - the core opens audio devices before placing, before ringing and every 5 seconds while a call is up
    (`emit_call_devices`, `reconcile_call` in `src/backend/worker/calls.rs`); the seam stops this in the `core`
    build;
  - the core's echo cancelling takes its reference from the speaker it plays to, with that device's clock
    (`src/call_audio/echo.rs`), and its chain also runs noise suppression, gain control and a high-pass filter;
  - while a call is up the core sends a real refusal to a second offer (`call_busy`), which stops every device
    ringing; the phone-only path (`ring_on_phone_only`) sends nothing and takes no call slot;
  - a ring lapses after `RING_LIMIT`, 120 s; answering a video offer without a camera is refused (`require_video`);
    group calls are on (`GROUP_CALLS_ENABLED`);
  - the call log is sent only when asked (`LoadCallLog`), at most 500 entries (`src/archive/calls.rs`); new entries
    arrive as messages; ZapFast's own entry is replaced by the primary phone's copy within `CALL_ENTRY_WINDOW`, 120 s
    (`retire_local_call_twins`);
  - Calls privacy is `CallAdd` with **Everyone** and **Known**, shown as "Silence unknown callers" (`src/privacy.rs`);
  - the core logs call ids at info level (`src/calls.rs`), which the bridge's scrubber masks after this change.
  The core has no hold, no delete-from-log and no decline-with-message command; this spec needs none of them.
- **The fork change's order:** its engine part touches only the core's call engine and call audio files, which no
  other item's fork change touches, and can go in at any time; its command part touches the command lists in
  `src/backend.rs` and the worker, which items 13 to 21's fork changes also touch, so it is rebased on theirs and
  goes in after them. The scrubber change is in `rust/zapfast-ffi/src/logging.rs`, which items 13 to 21 do not touch.
- **Overlaps** (2026-12-22, re-checked 2026-12-24): step 3a owns the conversation's top bar where the call button
  goes; step 3b owns the Calls tab's title bar, filters, FAB, the nav bar where the badge goes, and the app shell's
  top slot where the return bar goes; items 22 and 24 have nothing in common
  beyond the shared bridge files. None of their documents is edited here.

## Questions for the owner

1. **Hold during a mobile call.** The core cannot put a WhatsApp call on hold. When you answer a mobile call during a
   ZapFast call, hold it on this phone only (your microphone and their sound stop, the call stays up, and resumes
   after), instead of ending it? Recommendation: hold; the other person hears silence and isn't told.
   **Answer (owner, 2026-12-23):** yes. The review found the other person is told: see spec question 7.
2. **If WhatsApp won't keep a video call answered as voice.** If the plan's check finds WhatsApp drops or refuses a
   video call answered with the camera off, ring it as **"Incoming video call · answer on your phone"** with no
   Answer button (as for group calls), and log it, until item 26? Recommendation: yes, so the phone still rings and
   nothing breaks.
   **Answer (owner, 2026-12-23):** yes. Replaced by spec question 9, which makes this the behaviour.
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
   **Answer (owner, 2026-12-23):** yes. The review found the choices are different: see spec question 13.
6. **EGM review.** Run the EGM review on this spec before you accept it (installed for this session only)?
   Recommendation: run it, since calls reach real people and the fork's call engine changes.
   **Answer (owner, 2026-12-23):** yes.

From the EGM review (2026-12-24):

7. **The hold, built on mute.** The core tells the other person when you mute. Keep the local hold, built on the
   core's mute so the call stays up, which means the other person sees you as muted while you're on the mobile call?
   Recommendation: yes.
   **Answer (owner, 2026-12-24):** yes.
8. **Calls ZapFast doesn't ring.** Today a second call while you're on one is refused on every device. Ring every
   call ZapFast doesn't ring here (a second call, a group call, any call with ringing off here) on the primary phone
   only, with one quiet notice here, using a small extra fork change? Recommendation: yes.
   **Answer (owner, 2026-12-24):** yes.
9. **Video calls before item 26.** Show "Incoming video call · answer on your phone" instead of answering as voice,
   dropping the untested fork change? This changes intent question 3. Recommendation: yes.
   **Answer (owner, 2026-12-24):** yes.
10. **Delete from the Calls list.** Your primary phone's copy of a call replaces ZapFast's under a new id. Match
    deleted calls by chat, time and direction so they don't come back? Recommendation: yes.
    **Answer (owner, 2026-12-24):** yes.
11. **Quick replies on a locked phone.** Ask for an unlock before any quick reply when the phone or app lock is
    locked? Recommendation: yes.
    **Answer (owner, 2026-12-24):** yes.
12. **Two channels.** Split calls into "Incoming calls" (rings; the which-app sheet may turn it off) and a silent
    "Ongoing calls" that stays on? Recommendation: yes.
    **Answer (owner, 2026-12-24):** yes.
13. **Who can call you, corrected.** WhatsApp's choices are Everyone and "Silence unknown callers", not My contacts.
    Keep the Privacy row with those two? Recommendation: yes.
    **Answer (owner, 2026-12-24):** yes.

## Revisions

- 2026-12-23: the owner's six answers recorded ("proceed with your suggestions"; yes to each recommendation,
  including the EGM review).
- 2026-12-24: EGM review applied. The owner said yes to the review's seven decisions ("proceed with your suggestions
  in all"), recorded as spec questions 7 to 13; intent question 3 changed from answering video as voice to ringing it
  on the phone only (spec question 9). Core facts re-checked and corrected; the audio seam's contract stated; one
  phone-only rule for calls ZapFast does not ring; the Calls channel split into Incoming calls and Ongoing calls; the
  Calls list's data and deletion match stated; quick replies behind an unlock; call ids masked in logs; the fork
  change split in two; wording, slices, links and ACs fixed.
- 2026-12-24: accepted by the owner ("Accept it").
