# Spec: voice notes

**Status:** Draft
**Triage:** [TR-056](../../triage.md) · **Intent:** [intent.md](intent.md) · **Written:** 2026-12-22
**From:** [PRD §9.7](../../../PRD.md#97-voice-messages-voi) F-VOI-1 to F-VOI-7; F-SEC-8 · [TRD](../../../TRD.md) §7.5,
§8.6, T-08, T-10 · [DESIGN.md](../../design/DESIGN.md) §7 (motion, haptics), §8 ("Voice note", "Floating ongoing
card"), §11 "Conv", "VoiceRec", "Updates", §12, §13 · [build order](../../README.md#build-order) item 14
**Modules:** [04 Media, voice and expressions](../../system-review/04-media-voice-and-expressions.md), [03 Conversation and messaging](../../system-review/03-conversation-and-messaging.md), [02 Chat list and organization](../../system-review/02-chat-list-and-organization.md), [10 Platform](../../system-review/10-platform.md)
**EGM review:** not run

<!-- Status becomes: Accepted (owner, YYYY-MM-DD) | Superseded by change NNN.
     EGM review becomes the result line written by the egm-gate skill, or: skipped (role, YYYY-MM-DD): reason.
     It must be one of those two before the status is Accepted.
     Behaviour as a user or caller sees it. How to build it belongs in plan.md. -->

## Summary

Today a voice note or an audio file in a conversation is a placeholder bubble with its label, and the composer's mic
does nothing (items 9 and 12). This change plays them from their bubbles, with the waveform, a speed per chat and the
next unplayed voice notes following on, through the earpiece at the ear, and on in a small player card after leaving
the chat. It also records voice notes from the mic: hold to record, slide left to cancel, slide up to lock, then
pause, listen back, discard or send.

## Words used here

- **From [spec 019](../019-media-receive/spec.md#words-used-here) and spec 028 (item 13, still a draft on its own branch):**
  the owner, the core, the fork, the archive, the bridge, the fake core, the primary phone, this device, the chat is
  visible, moving the core, the meta line, an attachment, connected, an upload bubble.
- **A voice note:** an audio message recorded with a mic, which WhatsApp marks as push-to-talk and sends with a
  waveform. **An audio file:** any other audio message (a song or a recording sent as a file).
- **Unplayed:** an incoming voice note that has not been played in ZapFast since it started, and that the primary
  phone has not reported as played. ZapFast does not keep this across restarts (owner, intent question 2).
- **The recording panel:** the locked recording view that replaces the composer (DESIGN VoiceRec).
- **The player card:** the floating card above the nav bar that plays on after leaving the chat (DESIGN
  `FloatingOngoingCard`, F-VOI-6).
- **Spec question N** is a question at the end of this spec; **intent question N** is one in
  [intent.md](intent.md#open-questions).

## What will change

### The voice note bubble (F-VOI-3, DESIGN Conv and "Voice note")

- **Look:** as DESIGN Conv draws the incoming voice note: a 44 dp `primary` play button on the left, the waveform of
  28 bars, under it the elapsed or total time on the left and the meta line on the right, and a speed chip ("1×",
  "1.5×", "2×") at the end. Incoming and own bubbles keep their colours (spec 016); the played part of the waveform is
  `primary`, the rest `onSurfaceVariant` at 38 % (TRD §8.6).
- **The waveform** is the 64 bars the sender sent, drawn as 28. A voice note sent without one shows 28 even, low
  bars.
- **Time:** before playing, the note's length ("0:42"); while playing or paused part-way, the time played ("0:17").
  Notes of an hour or more read "1:02:05".
- **Unplayed:** an unplayed incoming voice note shows a small `primary` dot after its length; it goes once the note
  starts playing.
- **Play and pause:** a tap on the button plays or pauses; the button morphs between a circle (play) and a rounded
  square (pause) (DESIGN §7, play ↔ pause). Only one sound plays at a time in ZapFast: starting a voice note stops
  any other voice note, audio file or inline video, and starting a video stops the voice note.
- **Seeking:** dragging along the waveform moves the playing point, played or paused; a tap on the waveform moves it
  there. A note that has not started yet starts from the point dropped on when play is tapped.
- **Speed:** a tap on the chip goes 1× → 1.5× → 2× → 1×. The speed belongs to the chat: every voice note in it
  plays at that speed, it is kept by the core (`SetChatVoiceSpeed`) across restarts, and it changes at once if a note
  is playing. A chat with no speed set plays at 1×.
- **Played receipt (F-VOI-4):** when an incoming voice note starts playing for the first time in ZapFast, ZapFast
  tells the core it was played (`MarkPlayed`); the sender sees it as played if the account's read receipts are on
  (the core applies the account's setting, as it does for read receipts). Own notes and notes already reported as
  played send nothing.
- **Own voice notes** show their receipts in the meta line as other own messages do (spec 016), "played" included.
- **Replies:** a voice note can be replied to as any message; a quote of a voice note keeps the core's label
  ("Voice message (0:42)").

### Downloading voice notes and audio files

- **Before the file is here,** the play button shows the download arrow; a tap downloads and then plays by itself.
  While downloading it carries the wavy ring with a close icon that cancels; a failure shows "Retry" on the button,
  and "No longer available" when the primary phone no longer has it, as spec 019 does for other media.
- **By themselves** (owner, 2026-12-22, spec question 1): voice notes download as photos do (spec 019's automatic downloads: while the
  chat is visible and connected, for bubbles on screen), on unmetered and metered networks; audio files only on
  unmetered networks, as videos and documents. Roaming, Data Saver and the 64 MiB limit apply as in spec 019.

### Following on (F-VOI-4)

- When a voice note plays to its end in the open chat, the next unplayed voice note after it plays by itself, then
  the next, as long as the messages that follow are voice notes. The owner's own notes and played ones are passed
  over; any other message, an audio file included, ends the run. A note in the run that is not downloaded yet is
  downloaded first, then played.
- A note the owner paused, or seeked in and played to its end, follows on the same way. Leaving the chat ends the
  run when the note playing ends (see "The player card").

### The earpiece at the ear (F-VOI-5)

- While a voice note plays through the phone's speaker, holding the phone to the ear (the proximity sensor reads
  near) switches the sound to the earpiece and turns the screen off; touches do nothing while it is off.
- Taking the phone away turns the screen on and switches the sound back to the speaker; the note keeps playing
  (owner, 2026-12-22, spec question 3).
- With headphones or a Bluetooth headset connected, the sensor is not used and the sound stays on the headset.
- Audio files and the recording preview do not switch to the earpiece.

### Leaving the chat: the player card (F-VOI-6, DESIGN Updates)

- **Leaving the chat** for Chats or another tab while a voice note or an audio file plays keeps it playing, and the
  player card shows above the nav bar: the chat's avatar (48 dp), the chat's name, "Voice message · 0:17 / 0:42" (or
  "Audio · …" for an audio file), a 52 dp `primary` pause or play button and a close button.
- **Tap the card** opens the chat at that message. **Pause** pauses and keeps the card; **close** stops and removes
  it. The note ending removes the card; the run of unplayed notes does not go on from the card.
- **Opening another chat** stops the playback and removes the card.
- **ZapFast leaving the screen** (home, another app, the power button; not the earpiece turning it off) keeps the
  playback going (owner, 2026-12-22, spec question 2). A media notification shows while it plays or is paused,
  on the lock screen too: the chat's avatar and name, "Voice message" (or the audio file's name), the playing point and
  length, play or pause, and close. A tap on the notification opens ZapFast in that chat at that message; close stops
  the playback and removes both the notification and the card. Bluetooth and headset buttons play and pause.
- **Following on in the background:** a run of unplayed notes that started in the open chat goes on after ZapFast
  leaves the screen, with the played receipts sent as they start, and the notification follows each note. Leaving
  the chat inside ZapFast still ends the run when the playing note ends.
- **Ending:** the note or run ending, or a pause left for 10 minutes, removes the notification; the card stays in
  ZapFast while paused. Swiping ZapFast away from the recent apps stops the playback.
- The card waits on step 3b, which reworks the nav bar: if step 3b is not merged when the rest of this change is
  ready, the card moves to a follow-up and leaving the chat stops the playback (owner, intent question 3).

### Audio files

- **Look:** the document-style row of spec 019 with a play button in place of the type icon: the file's name (or
  "Audio" with no name), a thin seek line, the elapsed or total time and the size. No waveform, no speed chip, no
  unplayed dot, no played receipt, no following on.
- **Playback:** play, pause and seek as a voice note, at 1×, through the speaker or headphones; it plays on in the
  player card as a voice note does.

### Recording (F-VOI-1, F-VOI-2)

- **The mic** (the composer's 56 dp button while the field is empty, spec 018) becomes available. It still morphs to
  send when the owner types.
- **Hold to record:** pressing and holding the mic starts recording at once, with the `CONFIRM` haptic (DESIGN §7).
  While held, the composer shows a pulsing `error` dot, the timer ("0:04"), "‹ Slide to cancel" and, above the mic, a
  lock that the finger can slide up to; the mic grows under the finger.
- **Release** sends the voice note. A recording under one second is not sent; a tip reads **"Hold to record, release
  to send"**.
- **Slide left** past the cancel point discards the recording, with the `REJECT` haptic. **Slide up** to the lock
  locks it, with the `SEGMENT_TICK` haptic, and the recording panel replaces the composer.
- **The recording panel** (DESIGN VoiceRec): `surfaceContainerHigh`, radius 32; the pulsing dot, the timer and a
  "Hands-free" chip with a lock; the live waveform, 56 dp tall, moving with the voice; a row with discard
  (`errorContainer`, 56 dp), a connected group of preview play and pause, and send (64 dp `primary` circle); the hint
  "Hold the mic to record · slide left to cancel · slide up to lock".
- **Pause** stops the recording and keeps it; the button becomes a mic that resumes. **Preview play** is available
  while paused and plays what is recorded so far through the speaker, with its own waveform moving. Resuming adds to
  the same recording.
- **Discard** asks nothing and removes the recording, with `REJECT`. **Send** sends it, with `CONFIRM`.
- **TalkBack:** with TalkBack on, a double tap on the mic starts a locked recording directly, with the panel.
- **Reply:** in reply mode, the reply card stays above the recording, and the voice note replies to that message.
  Sending clears reply mode; discarding keeps it.
- **Text in the field:** the mic shows only when the field is empty, so recording never meets typed text. In edit mode
  there is no mic (spec 018).
- **Length:** at 15 minutes the recording stops by itself and stays in the panel, paused, to send or discard (spec
  question 4).
- **Interruptions:** a phone call, another app taking the microphone, or ZapFast leaving the screen while recording
  pauses the recording and locks it in the panel; nothing is sent by itself.
- **Back or leaving the chat** with a recording in the panel asks **"Discard voice message?"** with **Discard** and
  **Keep recording** (spec question 5).
- **Microphone permission:** the first hold asks for the microphone permission; that hold records nothing. Once
  granted, the next hold records. If the owner refuses, a snackbar reads **"Allow the microphone to record voice
  messages"**; refused for good, the snackbar adds **"Settings"**, which opens ZapFast's page in the phone's settings.

### Sending a voice note

- **On send** (release or the panel's send), the voice note shows at once as an upload bubble at the bottom: the
  voice note bubble with the recorded waveform and length, playable from the recording, and the clock in the meta
  line. When the core makes it a message, the bubble becomes that own message in place, with its receipts; the chat
  list shows "Voice message (0:12)".
- **Not connected:** the bubble reads "Waiting" and the voice note goes once connected, in order, without a tap, as
  long as ZapFast runs.
- **Failed** (spec question 6): the bubble keeps its waveform, shows "Retry" on its button and "Not sent" in the meta
  line; a tap on Retry sends it again as a new voice note, replying to the same message if it is still there. The
  message menu on it offers **Retry** and **Delete**.
- **Several voice notes** sent in a row go one at a time, in order, with media uploads from item 13.
- **When ZapFast is stopped** before a voice note is sent, it is lost, and its recording is deleted at the next start,
  as item 13's uploads.

### Other apps' sound (F-VOI-7)

- Playing or recording pauses music and video in other apps for as long as it lasts, in the background too.
- A phone call, or another app taking the sound, pauses the voice note or audio file; it does not resume by itself.
  Unplugging headphones or a Bluetooth headset going away pauses it too.

## What will not change

- **Text sending, replies, edits, drafts and the outbox** (spec 018); the mic↔send morph and its haptic.
- **Photos, videos, GIFs and documents** (spec 019, spec 028): how they look, download, play and upload; the inline
  video and the viewer keep their own sound rules, apart from stopping each other with voice notes.
- **The chat list's last-message line** ("Voice message (0:42)"), and typing presence: ZapFast does not tell the chat
  "recording audio" (the core has no command for it).
- **View-once voice notes, round video notes and stickers** stay as items 9 and 12 draw them (items 19 and 20).
- **Message notifications** for voice notes: item 16.
- **The core's own audio output** (cpal) is not used; ZapFast records and plays on the phone (TRD T-08, T-10).

## Rules and edge cases

- **One sound at a time** in ZapFast, from any bubble, the player card or the recording preview; recording stops any
  playback first.
- **Recording and playback never overlap:** holding the mic while a note plays stops the note.
- **Very short and very long notes:** a 1-second note shows "0:01"; long notes keep the bubble's width, only the time
  grows.
- **Silence:** a silent recording sends; its waveform is flat.
- **Group chats:** incoming voice notes show the sender's name above the bubble as other messages (spec 016);
  following on crosses senders.
- **The self chat ("You"):** voice notes are own messages there; they never count as unplayed and send no receipt.
- **A note deleted for everyone** while playing stops and becomes the deleted bubble (spec 016).
- **A chat that stops being writable** while recording: the recording is discarded and the composer is replaced as
  spec 018 says.
- **Unlinking** (item 6) stops playback, discards any recording and pending voice notes, and deletes their files.
- **Rotation** keeps the playing note, its point, the recording and the panel.
- **Dark and light, right to left, large text, reduced motion, TalkBack:** every control has a spoken label ("Play
  voice message, 42 seconds", "Speed, 1.5 times", "Record voice message", "Discard recording", "Send voice message");
  under reduced motion the dot does not pulse and the button does not morph; the live waveform still follows the
  voice.
- **Recordings** live only in ZapFast's private storage and are deleted once sent, discarded or failed and deleted,
  and at the next start for anything left.
- **Logs** never hold audio, file names, paths, chat names or waveforms (F-SEC-8).

## Alternatives considered

- **Remembering played notes across restarts:** the owner chose not to (intent question 2); after a restart a note
  counts as unplayed unless the primary phone reported it played.
- **The waveform at 48 bars** (TRD §8.6) instead of DESIGN's 28: DESIGN draws the looks (DESIGN §1.2), so 28.
- **Working out the waveform of notes sent without one,** by decoding the file on first play (TRD §7.5): extra work
  for few notes, since WhatsApp's apps send one; even bars instead.
- **Pausing when ZapFast leaves the screen:** simpler, with no media service or notification; the owner chose to
  keep playing with a notification (spec question 2).
- **Pausing when the phone leaves the ear** (as WhatsApp does): the owner chose to switch back to the speaker and keep
  playing (spec question 3).
- **Keeping an unsent recording as a draft** when leaving the chat: the core keeps text drafts only; this change
  asks before discarding (spec question 5).
- **Sending a recording at the 15-minute cap by itself:** a note sent without the owner's tap reaches real people;
  it stops and waits instead (spec question 4).

## Risks and limits

- **Sending reaches real people.** Hands-on recordings go only to "You" and the contact chat the owner named (intent
  question 6); tests use the fake core and made-up sound.
- **Memory:** the core takes a recording whole, as samples, to encode it: a 15-minute note is about 170 MB while it
  is encoded. The 15-minute cap bounds it; the plan says how the recording reaches the core.
- **Lost notes:** a voice note not yet sent when ZapFast is stopped is lost without a word.
- **Playing in the background** keeps a media service running while a note plays or waits paused; Android may
  limit it on some phones (battery savers on the OnePlus and the Moto). It is checked by hand on both.
- **Switching to the speaker** when the phone leaves the ear plays the rest aloud; that is the owner's choice
  (spec question 3).
- **The proximity sensor** differs between phones; the OnePlus and the Moto are checked by hand.
- **Privacy:** the microphone is used only while the owner holds the mic or the panel is recording; Android shows its
  own microphone dot meanwhile.

## Acceptance criteria

| ID | When | Then | Checked by |
|---|---|---|---|
| AC-1 | A chat with incoming and own voice notes and an audio file, in light and dark | The bubbles look as DESIGN Conv's voice note and "Audio files" say: button, 28 bars, time, meta line, speed chip; the audio row without waveform or chip | Screenshot tests |
| AC-2 | A voice note is played, paused, seeked by drag and by tap, and played to its end | The button morphs; time and played bars follow; playback starts from the dropped point | UI tests on the fake core; hands-on |
| AC-3 | The speed chip is tapped three times, the chat is left and ZapFast restarted | 1.5×, 2×, 1×; the chat keeps its speed after the restart; another chat stays 1× | Unit test; UI test; hands-on |
| AC-4 | An incoming voice note plays for the first time, then again; an own note; one played on the primary phone | `MarkPlayed` is sent once, for the first only; the unplayed dot goes | View model tests on the fake core |
| AC-5 | Three incoming unplayed voice notes, one played, then a text, then another voice note | The run plays the unplayed ones in order, passes the played one, stops at the text | View model tests |
| AC-6 | A voice note and an audio file not downloaded, on Wi-Fi and mobile data; a tap on each | Voice notes download by themselves on both; audio files only on Wi-Fi; a tap downloads and plays; cancel and Retry work | Repository and view model tests; hands-on |
| AC-7 | A voice note plays from the speaker and the phone goes to the ear and away; with headphones | Earpiece and screen off when near; screen on and back to the speaker, still playing, when away; with headphones nothing changes | Hands-on on the OnePlus and the Moto |
| AC-8 | A voice note plays and the owner goes back to Chats, pauses, opens the card, closes it; opens another chat | The card shows with name and times; pause, tap and close work; another chat stops it | UI tests; screenshot test of the card |
| AC-9 | ZapFast goes to the background while a note plays, during a run, with the screen locked | It keeps playing and the run goes on; the notification shows with play, pause and close, on the lock screen too; its tap opens the chat; close stops it; a 10-minute pause removes it | Service and notification tests; hands-on on the OnePlus and the Moto |
| AC-10 | Hold the mic and release after 3 s; after 0.5 s | A 3-second voice note is sent; the short one is not, and the tip shows | UI tests on the fake core; hands-on in "You" |
| AC-11 | Hold, slide left; hold, slide up | Cancel discards with `REJECT`; lock shows the panel with `SEGMENT_TICK`; start played `CONFIRM` | UI tests; haptics by hand on the phone |
| AC-12 | In the panel: pause, preview, resume, discard; and pause, send | Preview plays what was recorded; resume adds to it; discard removes it; send sends the whole recording | UI tests; hands-on |
| AC-13 | Recording reaches 15 minutes | It stops and stays in the panel, paused | Unit test of the recorder with a fake clock |
| AC-14 | A call comes in, or ZapFast leaves the screen, while holding the mic | The recording pauses, locked in the panel; nothing is sent | UI test; hands-on |
| AC-15 | Back with a recording in the panel | "Discard voice message?" with Discard and Keep recording | UI test |
| AC-16 | The first hold with no permission; refused; refused for good | The permission is asked and nothing records; the snackbar; the snackbar with Settings | UI tests with a permission fake; hands-on |
| AC-17 | A voice note is sent while connected, while not connected, and fails | Upload bubble then the own message; "Waiting" then sent once connected; "Retry" and "Not sent", and Retry sends a new note | View model and repository tests on the fake core; screenshot tests of each state |
| AC-18 | A voice note in reply mode | It replies to the message; reply mode clears on send, stays on discard | View model test; hands-on in "You" |
| AC-19 | Music plays in another app, then a voice note plays; a call arrives during a note; headphones are unplugged | The music pauses; the note pauses and does not resume | Unit tests of the player rules; hands-on |
| AC-20 | Sent, discarded, failed and deleted, unlinked, and at the next start | No recording is left in ZapFast's storage | Unit test of the clean-up |
| AC-21 | TalkBack, reduced motion, right to left, large text, rotation | Spoken labels as listed; double tap on the mic starts a locked recording; no pulse or morph under reduced motion; layouts hold; rotation keeps playback and recording | Screenshot tests (RTL, large text); UI tests; hands-on with TalkBack |
| AC-22 | Logs during recording, sending and playing | No audio, file name, path, chat name or waveform | Unit tests of `toString`s; logcat on the phone |
| AC-23 | A voice note recorded in ZapFast is received on the primary phone | It is a WhatsApp voice note with its waveform and length, and plays | Hands-on in "You" |

## Concerns

- **TRD §8.6 says 48 bars, DESIGN §8 says 28.** DESIGN decides the looks (DESIGN §1.2); TRD §8.6 should read 28.
  That is the owner's edit (SDLC-GUIDE 7.18), or a line in this change's pull request if the owner agrees.
- **No DESIGN mock for holding the mic before locking, the audio file bubble, the upload states of a voice note or
  the player card inside a conversation.** This spec describes them from DESIGN's parts (§8) and the Conv and
  VoiceRec mocks; their screenshots are shown to the owner as the DESIGN §13 check.
- **A failed voice send** reaches the app only as a general error with no message (the core's `Sent` with an empty
  id), so the app cannot always tell which voice note failed (spec question 6). Item 13 makes a fork change for the
  same gap in media uploads (spec 028, question 4).
- **Playing in the background needs a media playback service** (Android's `mediaPlayback` foreground service and a
  media session). TRD §7.1's manifest lists only the connection and call services; the plan adds this one, and TRD
  should list it (the owner's edit, SDLC-GUIDE 7.18, or a line in this change's pull request).
- **Step 3b** reworks the nav bar the player card sits above; the card is built after it (owner, intent question 3).
- **Build order:** documents only now; the build waits for steps 2b and 3a and for item 13 (owner, 2026-12-22).

## Questions for the owner

1. **Downloading by themselves.** Voice notes download by themselves on Wi-Fi and on mobile data, as photos do; audio
   files only on Wi-Fi, as videos and documents do. Right? Recommendation: yes; voice notes are small and are
   usually played at once.
   **Answer (owner, 2026-12-22):** yes: voice notes on Wi-Fi and mobile data, audio files only on Wi-Fi.
2. **ZapFast leaving the screen.** Pause the voice note when ZapFast goes to the background (home, another app, the
   power button), or keep playing with a media notification to control it? Recommendation: pause for now; playing on
   in the background needs a media notification and service, which can be later work.
   **Answer (owner, 2026-12-22):** keep playing, with a media notification.
3. **Away from the ear.** When the phone leaves the ear, pause the note (as WhatsApp does), or switch back to the
   speaker and keep playing? Recommendation: pause, so the sound never jumps to the loudspeaker.
   **Answer (owner, 2026-12-22):** switch back to the speaker and keep playing.
4. **The 15-minute cap.** At 15 minutes, stop and wait in the panel for send or discard, or send by itself?
   Recommendation: stop and wait.
   **Answer (owner, 2026-12-22):** stop and wait in the panel.
5. **Leaving with a recording.** Ask "Discard voice message?" when the owner leaves the chat with a recording in the
   panel, or keep it as a voice draft for later? Recommendation: ask; a voice draft needs storage the core does not
   have.
   **Answer (owner, 2026-12-22):** ask "Discard voice message?".
6. **Failed voice sends.** For "Retry" on exactly the voice note that failed, the core should say which voice note
   failed. Add voice notes to item 13's fork change (one fork pull request if item 13's is not yet made, otherwise a
   small one of this item's own), or leave it: a failed voice note's bubble goes away and a general "Couldn't send
   the voice message" notice shows, with no Retry. Recommendation: the fork change, joined to item 13's if it is
   still open.
   **Answer (owner, 2026-12-22):** yes, the fork change, joined to item 13's if it is still open.
7. **EGM review of this spec.** Run it in this cloud session before you accept the spec (as item 13 did), or skip
   it? Recommendation: run it.
   **Answer (owner, 2026-12-22):** run it before the spec is accepted.

## Revisions

- 2026-12-22: the owner's seven answers recorded; playing in the background with a media notification and
  the speaker away from the ear written in.
