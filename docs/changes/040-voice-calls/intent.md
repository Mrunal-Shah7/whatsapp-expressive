# Intent: voice calls

**Status:** Accepted (owner, 2026-12-22)
**Triage:** [TR-068](../../triage.md) · **Raised by:** Owner · **Written:** 2026-12-22 by Claude, with the owner
**From:** [PRD §9.13](../../../PRD.md#913-calls-cal) F-CAL-1 to F-CAL-5, F-CAL-7, F-CAL-8, F-CAL-10 to F-CAL-13;
[PRD §9.14](../../../PRD.md#914-notifications-and-background-not) F-NOT-11 (the calls half);
[PRD §11.6](../../../PRD.md#116-calls), D-25 (`IncomingCallActivity`); [TRD §7.10](../../../TRD.md#710-calls-f-cal-),
T-11, §4 (the `CallAudioIo` seam), TR-6, TR-9; DESIGN §11 "Calls", "VoiceCall", "IncomingCall",
`screens/Calls-*.png`, `screens/VoiceCall-*.png`, `screens/IncomingCall-*.png`
**Build order:** 25

<!-- Status becomes: Accepted (owner, YYYY-MM-DD) | Rejected (owner, date): reason | Superseded by change NNN.
     Why and for whom. No solution design, no file names. -->

## Problem

ZapFast cannot place, ring for or answer a call. The Calls tab is a placeholder ("Your calls will live here."), the
conversation has no call button, and an incoming call shows nowhere: the owner learns of it only from the primary
phone, or afterwards from the "Missed voice call" line in the chat list and the call row in the conversation (items 7
and 9 draw those from the messages the core already stores). So the owner still has to pick up the primary phone for
every call, which is the main thing a daily-driver client on a second phone is for.

The core already has the WhatsApp side of a 1:1 voice call: place a call (`StartCall`, with video or not), answer,
decline, hang up, mute, choose the microphone and speaker, and read the call log (`LoadCallLog`); it reports every
change of the live call (`Event::Call`, with the phase from placing through ringing, connecting and active to ended,
who placed it, mute, video and how it ended), calls answered or declined on another of the owner's devices (the
outcome "answered elsewhere" and "declined elsewhere"), and the log (`Event::CallLog`). The bridge carries none of
these: it drops every call command and event today. And the core plays and records call audio itself, through the
desktop audio library, which on Android gets none of the phone's own echo cancelling, noise suppression and gain
control; the TRD decided (T-11) that on Android the app owns the microphone and speaker and swaps audio frames with
the core's call engine, through a seam the fork does not have yet (`CallAudioIo`, TRD §4).

The PRD's words:

> **F-CAL-1** (P0): Calls tab: call log (core `LoadCallLog`) with direction, type, missed state, time and duration.
> Tap the row icon to call back; long-press to delete.
>
> **F-CAL-2** (P0): Place 1:1 **voice** and **video** calls from the conversation, the call log or contact info
> (core `StartCall`).
>
> **F-CAL-3** (P0): Incoming calls ring with a full-screen incoming UI on the lock screen and a CallStyle
> notification with Answer and Decline (core `AnswerCall`, `DeclineCall`).
>
> **F-CAL-4** (P0): Calls are integrated with Android Telecom (self-managed): audio routing (earpiece, speaker,
> Bluetooth, wired), interaction with cellular calls (hold/decline), and the system's ongoing-call chip.
>
> **F-CAL-5** (P0): In-call screen (M3E): large avatar in a morphing MaterialShape that pulses with the remote audio
> level, the name, a timer and the call state. A ButtonGroup of controls: mute, speaker/route picker, video toggle,
> flip camera, end (a large red pill).
>
> **F-CAL-7** (P0): The proximity sensor turns the screen off for voice calls at the ear.
>
> **F-CAL-8** (P1): Calls answered elsewhere (on the phone) are reflected correctly (core `PhoneOnlyCall`).
>
> **F-CAL-10** (P1): Missed-call notification with Call back and Message actions.
>
> **F-CAL-11** (P1): Decline an incoming call with a quick-reply message (preset chips, or edit one)
> **[VERIFY@M0: core support]**.
>
> **F-CAL-12** (P1): The Calls item in the nav bar shows a badge with the number of unseen missed calls.
>
> **F-CAL-13** (P1): The Calls tab has All and Missed filters and a "New call" FAB that opens the contact picker.
>
> **F-NOT-11** (P1): If the official WhatsApp app is installed on the same phone, onboarding asks once which app owns
> message notifications and which owns calls; ZapFast stays silent for what it doesn't own.

Video (F-CAL-6, and the video toggle and flip camera of F-CAL-5) is item 26; group calls (F-CAL-9) are item 31.

## Proposed outcome

- **Calls tab.** The call log, newest first: avatar, name (in the error colour when missed), direction icon, "Today,
  09:15 · 12 min", and a call button on each row that calls back. All and Missed filters. A "New call" button that
  opens the contact list (item 21's) to pick someone to call.
- **Placing a call.** A voice call button on the conversation's top bar (1:1 chats), on each Calls row, in the New
  call picker and in contact info (item 21 left the place for it). The in-call screen opens at once and says
  "Calling…", then "Ringing", then the timer once the other person answers.
- **Ringing.** An incoming call rings with the phone's ringtone, as a call notification with Answer and Decline, and
  over the lock screen with the IncomingCall screen (the breathing hero shape, Decline and Answer, and the
  quick-reply chips that decline with a message). If ZapFast is in front, the same screen shows inside it.
- **In the call.** The VoiceCall screen: the rotating SoftBurst, the hero shape breathing with the other person's
  voice, name, timer and call state, the route chip, and the controls: mute, the route picker (earpiece, speaker,
  Bluetooth, wired), and End. Leaving the screen keeps the call going, with Android's ongoing-call chip and a call
  notification that brings it back.
- **The phone's own calls.** A mobile call arriving during a ZapFast call can be answered, which puts the ZapFast
  call on hold, or declined, through Android's own call handling; a ZapFast call arriving during a mobile call does
  the same the other way.
- **At the ear.** On the earpiece, the screen turns off when the phone is at the ear.
- **Answered or declined elsewhere.** A call picked up or refused on the primary phone or another linked device stops
  ringing here and is logged as such.
- **Missed calls.** A notification with Call back and Message, and a badge on the Calls tab with the number of
  missed calls not yet seen.
- **Which app rings.** When the official WhatsApp app is also on this phone, ZapFast asks once which app should ring
  for calls, so the phone does not ring twice for one call.
- **Sound.** The call audio goes through the phone's own voice-call path, with its echo cancelling and noise
  suppression, so the owner can talk on the speaker without the other person hearing themselves.

The owner would notice it the first time the second phone rings for a WhatsApp call and they answer it there.

## Affected users and systems

- **Users:** the owner, on the OnePlus Nord CE 4 and the Moto, and the people they call or who call them.
- **Modules:** [06 Calls](../../system-review/06-calls.md) (all of it: the Calls tab, the incoming and in-call
  screens, the call service and state, Telecom, call audio, proximity), [08 Notifications and system
  integration](../../system-review/08-notifications-and-system.md) (the Calls and Missed calls channels, the call
  notifications, the full-screen permission, which app rings), [03 Conversation and
  messaging](../../system-review/03-conversation-and-messaging.md) (the call button in the top bar),
  [02 Chat list and organization](../../system-review/02-chat-list-and-organization.md) (the nav bar's Calls badge),
  [05 Chat info, groups and contacts](../../system-review/05-chat-info-groups-and-contacts.md) (the call button in
  contact info, the New call picker), [10 Platform](../../system-review/10-platform.md) (the bridge's call commands
  and events, the audio frame exchange, the fork change, new permissions).
- **Outside systems:** WhatsApp's servers, the owner's primary phone and other linked devices (they ring too, and see
  what ZapFast answered or declined), the other person's WhatsApp (they are rung, and hear the owner), Android
  Telecom and the mobile network's own calls, Bluetooth and wired headsets.

## Constraints

- **Documents now, build later** (owner, 2026-12-22): only the intent, spec and plan are written now. The plan's
  part 1 (bridge, data, service, audio and core work, no screens) is written after the spec; part 2 (the screens)
  after the overhaul steps it touches: step 3a (the conversation, TR-052, change 025, merged: its top bar takes the
  call button) and step 3b (the chat list and shell, TR-053, change 026: the Calls tab, its title bar, filters, FAB
  and the nav badge). It is built in the owner's own Claude Code session.
- **Work it meets** (checked 2026-12-22 on `main` and the open pull requests):
  - **Item 16** (TR-058, change 031, plan part 1 agreed) left the **Calls** and **Missed calls** channels and the
    calls half of F-NOT-11 to this item, and builds the notification code and the which-app sheet for messages that
    this item follows. The missed-call notification uses its rules for a tap that opens a chat.
  - **Item 21** (TR-063, change 036, plan part 1 agreed) left a place in contact info for the call buttons and makes
    the contact list that the New call picker (F-CON-4's third picker) reuses with its A–Z scroller.
  - **Item 14** (TR-056, change 029, plan part 1 agreed) uses the proximity sensor and the earpiece for voice notes
    and asks for the microphone. A call stops voice-note playback and recording; the proximity and earpiece handling
    is shared, and whichever item is built first writes it. The microphone permission is asked once for both.
  - **Item 15** (TR-057): call links (`call.whatsapp.com`) are not handled; they join group calls, which are item 31.
  - **Items 13, 17, 18, 19, 20 and 11** (change 022): nothing in common found beyond the shared bridge files.
  - **Items 22, 23 and 24** (written in parallel): item 22's group info has no call button until item 31; item 23's
    locked chats decide what a call from a locked chat shows (until then, the name, as any other chat); item 24 has
    nothing in common.
  - **Item 26** (video) builds on this item's call service, state and screens; item 31 adds group calls.
- **One fork change, bundled** (TR-036): the audio seam (TRD §4, `CallAudioIo`) so the app's microphone and speaker
  frames reach the call engine, if the owner agrees (question 1). It touches the core's call audio and call files,
  which no other item's fork change touches; it also adds to the command and event lists in the core's backend and
  worker files, as items 13 to 21 do, so it is rebased on theirs and goes in after them. Everything else is in the
  core's `core` feature today, which the spec confirms command by command.
- **The real account and other people.** A call rings a real person and everyone's linked devices; answering,
  declining and declining with a message reach the caller, and a declined-with-message sends a real message.
  Hands-on runs call only the people and chats the owner names for that run (CLAUDE.md "Safety"; question 10). CI
  and screenshot tests use `FakeCoreBridge` and DESIGN §12 sample data only.
- **New permissions:** the microphone (shared with item 14), managing its own calls through Telecom, a phone-call
  foreground service, and full-screen notifications for the lock screen (Android 14 lets the owner turn it off; the
  TRD's onboarding check and card). No contacts or phone-state permission.
- **What must not change:** the call rows in the conversation and the "Missed voice call" line in the chat list, as
  items 7 and 9 built them; the connection service's own notification and lifecycle (change 006); the layering
  rules (TRD §6.2).
- Names, numbers and call audio never go into logs, fixtures, screenshots or commits (PRD F-SEC-8); audio is never
  recorded or stored.

## Open questions

For the owner, in one message. Each has a recommendation.

1. **Who plays and records the call's sound.** The TRD (T-11) has ZapFast own the microphone and speaker and swap
   audio with the core's call engine, so the phone's own echo cancelling, noise suppression and gain control work.
   That needs one fork change (the `CallAudioIo` seam). The other way, the core keeps its own desktop audio library,
   with no fork change but no phone echo cancelling (the core's software one only). Recommendation: the TRD's way,
   as this item's one fork change; the spec checks the echo on both phones' speaker, earpiece and Bluetooth (TRD
   TR-6).
   **Answer (owner, 2026-12-22):** yes.

2. **Which app rings (F-NOT-11, calls).** When the official app is on this phone, ask once, as item 16 does for
   messages, in its own sheet: "Which app should ring for calls?", with **ZapFast** (turn off WhatsApp's call
   notifications, with a button to its settings) or **WhatsApp** (turn off ZapFast's Calls channel, with a button to
   ZapFast's settings), and the answer kept in Android's switches? When ZapFast's Calls channel is off it shows no
   ringing screen either, but still logs the call and, unless Missed calls is off too, notifies a missed one.
   Recommendation: yes, a separate sheet the first time the chat list opens after this item.
   **Answer (owner, 2026-12-22):** yes.

3. **Incoming video calls before item 26.** ZapFast cannot show or send video yet. Ring as "Incoming video call"
   and, when answered, carry on as a voice call with the camera off and a line that video comes with a later update?
   Or show the call only as "Answer on your phone"? Recommendation: answer as voice; the other person sees the
   camera off.
   **Answer (owner, 2026-12-22):** yes.

4. **Group calls before item 31.** The core can join group calls, but F-CAL-9 is item 31. For an incoming group
   call, show a quiet notification "Group call from …, answer on your phone" with no ringing screen, as the core
   does for its phone-only calls? Recommendation: yes.
   **Answer (owner, 2026-12-22):** yes.

5. **Decline with a message (F-CAL-11).** The core has no command for it. Decline, then send the text into that
   chat as an ordinary message. Show four preset chips plus "Write your own", as DESIGN's IncomingCall has?
   Recommendation: yes, with presets "Can't talk now. Call you later?", "I'll call you right back.", "I'm on my
   way." and "Can't talk now. What's up?" (the spec fixes the wording; the owner can change it in item 28).
   **Answer (owner, 2026-12-22):** yes.

6. **Deleting from the call log (F-CAL-1, long press).** The core has no command to delete a call entry; entries are
   the call messages in each chat. Remove an entry from ZapFast's Calls tab only (it stays in the chat and on the
   phone), with a long press to select and delete? Or leave deleting out for now? Recommendation: remove from
   ZapFast's list only, and say so in the confirmation ("Removes it from this list on ZapFast only").
   **Answer (owner, 2026-12-22):** yes.

7. **Video buttons until item 26.** F-CAL-2 places video calls too. Hide the video call buttons (conversation, Calls
   rows, contact info) and the video and flip-camera controls in the call until item 26, with no dead entries, as
   items 17 and 21 did? Recommendation: yes; a Calls row for a past video call calls back with voice.
   **Answer (owner, 2026-12-22):** yes.

8. **What "unseen" means for the badge (F-CAL-12).** Count missed calls that arrived after the Calls tab was last
   opened in ZapFast; seeing them on the primary phone does not clear the badge (the core cannot tell). Opening the
   Calls tab clears it, and so does tapping the missed-call notification. Recommendation: yes.
   **Answer (owner, 2026-12-22):** yes.

9. **Asking for permissions.** Ask for the microphone the first time a call is placed or answered (once for calls
   and voice notes), and, if full-screen notifications are off, show a card on the Calls tab that opens the
   setting, rather than adding steps to onboarding? Recommendation: yes; onboarding stays as item 6 built it.
   **Answer (owner, 2026-12-22):** yes.

10. **Hands-on runs.** Calls ring real people. Which calls may a run make? Recommendation: call and be called only
    by the test contact chat named for the run, with that person told before the run; check "answered elsewhere"
    and "declined elsewhere" with the owner's primary phone; decline with a message only on that same chat; no call
    to anyone else, and no group call.
    **Answer (owner, 2026-12-22):** yes.

## Revisions

- 2026-12-22: the owner's answers recorded under each question (yes to every recommendation, the fork change for
  call audio included; "proceed with your suggestions on all").
- 2026-12-22: accepted by the owner.
