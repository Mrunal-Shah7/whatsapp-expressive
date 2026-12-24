# Spec: voice notes

**Status:** Accepted (owner, 2026-12-22)
**Triage:** [TR-056](../../triage.md) · **Intent:** [intent.md](intent.md) · **Written:** 2026-12-22
**From:** [PRD §9.7](../../../PRD.md#97-voice-messages-voi) F-VOI-1 to F-VOI-7; F-SEC-8; NFR-7 · [TRD](../../../TRD.md)
§7.5, §8.6, T-08, T-10 · [DESIGN.md](../../design/DESIGN.md) §7 (motion, haptics), §8 ("Voice note", "Floating
ongoing card"), §11 "Conv", "VoiceRec", "Updates", §12, §13 · [build order](../../README.md#build-order) item 14
**Modules:** [04 Media, voice and expressions](../../system-review/04-media-voice-and-expressions.md), [03 Conversation and messaging](../../system-review/03-conversation-and-messaging.md), [02 Chat list and organization](../../system-review/02-chat-list-and-organization.md), [10 Platform](../../system-review/10-platform.md)
**EGM review:** spec 2026-12-22: 1 blocker, 14 major, 12 nit; 20 fixed, 1 contested, 4 escalated, 2 declined

<!-- Status becomes: Accepted (owner, YYYY-MM-DD) | Superseded by change NNN.
     EGM review becomes the result line written by the egm-gate skill, or: skipped (role, YYYY-MM-DD): reason.
     It must be one of those two before the status is Accepted.
     Behaviour as a user or caller sees it. How to build it belongs in plan.md. -->

## Summary

Today a voice note or an audio file in a conversation is a placeholder bubble with its label, and the composer's mic
does nothing (items 9 and 12). This change plays voice notes from their bubbles, with the waveform and a speed per
chat. When one ends, the next unplayed voice notes play after it. Held to the ear, the sound moves to the earpiece.
After leaving the chat, playback goes on in a small player card, and after leaving ZapFast, in a media notification.

It also records voice notes from the mic: hold to record, slide left to cancel, slide up to lock, then pause, listen
back, discard or send. A voice note that has not been sent when ZapFast stops comes back at the next start, ready to
retry or delete.

## Words used here

- **The owner:** the person whose WhatsApp account ZapFast is linked to.
- **The core:** the Rust WhatsApp client that ZapFast runs (`core/zapfast`). **The fork:** the owner's copy of the
  core, which ZapFast builds from; a change to the core is a pull request there. **The fake core:** the stand-in for
  the core in the app's tests.
- **The primary phone:** the phone where WhatsApp itself runs, which ZapFast is linked to as a companion device.
- **From [spec 016](../016-conversation/spec.md) and [spec 019](../019-media-receive/spec.md#words-used-here):**
  the **meta line** (the time and receipt ticks at a bubble's bottom), **the chat is visible** (the conversation is
  on screen, also under the viewer), **connected** (to WhatsApp, through ZapFast's connection).
- **An upload bubble:** an own message shown before the core has sent it, as
  [spec 028](../028-media-send/spec.md) (item 13) defines for media.
- **A voice note:** an audio message recorded with a mic, which WhatsApp marks as push-to-talk and sends with a
  waveform. **An audio file:** any other audio message (a song or a recording sent as a file).
- **Unplayed:** an incoming voice note the core does not hold as played: not played in ZapFast, and not reported as
  played by the primary phone. The core keeps this across restarts.
- **A run:** the voice notes that play one after another, by themselves, after a voice note ends ("Following on").
- **ZapFast in the background:** ZapFast not on the screen, because the owner went home or to another app, or pressed
  the power button. The earpiece turning the screen off is not the background.
- **The recording panel:** the locked recording view that replaces the composer (DESIGN VoiceRec).
- **The player card:** the floating card above the nav bar that plays on after leaving the chat (DESIGN
  "Floating ongoing card", the app's `FloatingOngoingCard`; F-VOI-6).
- **Item N** is a line of the [build order](../../README.md#build-order): items 6 (linking), 9 (conversation
  reading) and 12 (media receive) are merged; item 13 (media send) has its spec accepted; items 16 (message
  notifications), 19 (stickers and GIFs), 20 (polls, view-once and more) and 23 (privacy and security) are not
  started. **Step N** is a step of [change 020](../020-expressive-overhaul/spec.md), the expressive overhaul: step 3a
  reworks the conversation and composer, step 3b the chat list and nav bar; neither is merged.
- **Spec question N** is a question at the end of this spec; **intent question N** is one in
  [intent.md](intent.md#open-questions).

## What will change

### The voice note bubble (F-VOI-3; DESIGN Conv and "Voice note")

- **Look:** as DESIGN Conv draws the incoming voice note, with DESIGN's sizes: the play button on the left, the
  waveform, under it the elapsed or total time on the left and the meta line on the right, and a speed chip ("1×",
  "1.5×", "2×") at the end. Incoming and own bubbles keep their colours (spec 016); the played part of the waveform is
  `primary`, the rest `onSurfaceVariant` at 38 % (TRD §8.6). The waveform is the design system's `WaveformSeekBar`.
- **The waveform** is the 64 bars the sender sent, drawn as 28. A voice note sent without one shows 28 even, low
  bars.
- **Time:** before playing, the note's length ("0:42"); while playing or paused part-way, the time played ("0:17").
  Notes of an hour or more read "1:02:05".
- **Unplayed:** an unplayed incoming voice note shows a small `primary` dot after its length; it goes once the note
  starts playing, here or on the primary phone.
- **Play and pause:** a tap on the button plays or pauses; the button morphs between a circle (play) and a rounded
  square (pause) (DESIGN §7, play ↔ pause). See "One sound at a time" in Rules.
- **Seeking:** dragging along the waveform moves the playing point, with `WaveformSeekBar`'s tick as it crosses bars;
  a tap on the waveform moves the point there. This works while playing or paused. On a note not started yet, play
  starts from the point dropped on.
- **Speed:** a tap on the chip goes 1× → 1.5× → 2× → 1×. The speed belongs to the chat: every voice note in it plays
  at that speed. ZapFast reads it from the chat and keeps it in the core (`SetChatVoiceSpeed`), so it holds across
  restarts; it changes at once if a note is playing. A chat with no speed set plays at 1×.
- **Played receipt (F-VOI-4):** when an incoming unplayed voice note starts playing, ZapFast tells the core it was
  played (`MarkPlayed`) and always asks for the receipt, as spec 016 does for read receipts. The core keeps it as
  played, also across restarts, and sends the receipt as WhatsApp's rules and the account's setting say: in one-to-one
  chats only when the account's read receipts are on, in groups always. With them off, only the owner's own devices
  hear of it, so the primary phone shows it played. Own notes and played notes send nothing.
- **Own voice notes** show their receipts in the meta line as other own messages do (spec 016), "played" included.
- **Replies:** a voice note can be replied to as any message; a quote of a voice note keeps the core's label
  ("Voice message (0:42)").
- **"Voice message"** is the on-screen word for a voice note, as WhatsApp uses it.

### Audio files

- **Look:** the document row of spec 019 with a play button in place of the type icon: the file's name (or "Audio"
  with no name), a thin seek line, the elapsed or total time and the size. No waveform, no speed chip, no unplayed
  dot, no played receipt; an audio file is never part of a run.
- **Playback:** play, pause and seek as a voice note, at 1×, through the speaker or headphones. It plays on in the
  player card and the notification as a voice note does.

### Downloading voice notes and audio files

- **Before the file is here,** the play button shows the download arrow; a tap downloads and then plays by itself.
  While downloading it carries the wavy ring with a close icon that cancels; a failure shows "Retry" on the button,
  and "No longer available" when the primary phone no longer has it, as spec 019 does for other media.
- **Automatic downloads** (owner, 2026-12-22, spec question 1): voice notes download as photos do under spec 019's
  automatic downloads (while the chat is visible and connected, for bubbles on screen), on unmetered and metered
  networks; audio files only on unmetered networks, as videos and documents do. Roaming, Data Saver and the 64 MiB
  limit apply as in spec 019. A full phone shows spec 019's "Phone storage is full" and pauses automatic downloads.

### Following on (F-VOI-4)

- **A run:** when a voice note plays to its end, the next unplayed incoming voice note after it plays by itself,
  then the next, as long as the messages that follow are voice notes. Own notes and played ones are passed over; any
  other message, an audio file included, ends the run. In a group the run crosses senders.
- A note reaches its end the same way whether or not the owner paused it or moved its playing point on the way.
- **In the open chat,** a note in the run that is not downloaded yet is downloaded first, then played.
- **After leaving the chat or with ZapFast in the background** (owner, 2026-12-22, spec question 9), the run goes on:
  each next note downloads as if the owner had tapped it, but not on roaming or with Data Saver on, where the run
  ends at the first note not downloaded. Each note sends its played receipt as it starts. The chat is not marked
  read, since it is not visible (spec 016). The player card and the notification follow each note.
- A run never starts from a note the owner did not play, and never continues past the chat the note is in.

### The earpiece at the ear (F-VOI-5)

- While a voice note plays through the phone's speaker, holding the phone to the ear (the proximity sensor reads
  near) switches the sound to the earpiece and turns the screen off; touches do nothing while it is off.
- Taking the phone away turns the screen on and switches the sound back to the speaker; the note keeps playing
  (owner, 2026-12-22, spec question 3). The volume stays as the owner set it.
- With headphones or a Bluetooth headset connected, the sensor is not used and the sound stays on the headset.
- Audio files and the recording preview do not switch to the earpiece.

### Leaving the chat: the player card (F-VOI-6; DESIGN Updates)

- **Leaving the chat** for Chats or another tab while a voice note or an audio file plays keeps it playing, and the
  player card shows above the nav bar, as DESIGN Updates draws it: the chat's avatar, the chat's name, "Voice message ·
  0:17 / 0:42" (or "Audio · …" for an audio file), a pause or play button and a close button.
- **Tap the card** opens the chat at that message. **Pause** pauses and keeps the card; **close** stops and removes
  it. The note or the run ending removes the card.
- **Opening another chat** stops the playback and removes the card.

### Playing in the background (owner, 2026-12-22, spec question 2)

- **ZapFast in the background** keeps the playback going. A media notification shows while it plays or is paused:
  the chat's avatar and name, "Voice message" (or the audio file's name), the playing point and length, play or
  pause, and close.
- **On the lock screen** the notification shows the same, the chat's name and picture included (owner, 2026-12-22,
  spec question 11). Later privacy features (locked chats, item 23) can hide them; that is their change.
- **Controls:** a tap on the notification opens ZapFast in that chat at that message; close stops the playback and
  removes both the notification and the card. Bluetooth and headset buttons play and pause.
- **Ending:** the note or the run ending removes the notification. While paused, the notification can be swiped away,
  which stops the playback, and Android may take it away after a while as it does for other players; the card stays
  in ZapFast while paused. Swiping ZapFast away from the recent apps stops the playback.

### When step 3b is late (owner, intent question 3; spec question 10)

- The player card sits above the nav bar that step 3b reworks, so it is built after step 3b. If step 3b is not
  merged when the rest of this change is ready, the player card, playing in the background and its notification
  move to a follow-up together. Until then, leaving the chat or ZapFast going to the background stops the playback,
  and a run ends with it.

### Recording (F-VOI-1, F-VOI-2)

- **The mic** (the composer's send button while the field is empty, spec 018) becomes available. It still morphs to
  send when the owner types.
- **Hold to record:** pressing and holding the mic starts recording at once, with the `CONFIRM` haptic (DESIGN §7).
  While held, the composer shows a pulsing `error` dot, the timer ("0:04"), "‹ Slide to cancel" and, above the mic, a
  lock that the finger can slide up to; the mic grows under the finger.
- **Release** sends the voice note. A recording under one second is not sent; a tip reads **"Hold to record, release
  to send"**.
- **Slide left** past the cancel point discards the recording, with the `REJECT` haptic. **Slide up** to the lock
  locks it, with the `SEGMENT_TICK` haptic, and the recording panel replaces the composer.
- **The recording panel,** as DESIGN VoiceRec draws it: the pulsing dot, the timer and a "Hands-free" chip with a
  lock; the live waveform, moving with the voice; a row with discard, a connected group of preview play and pause,
  and send; the hint "Hold the mic to record · slide left to cancel · slide up to lock".
- **Pause** stops the recording and keeps it; the button becomes a mic that resumes. **Preview play** is available
  while paused and plays what is recorded so far through the speaker, with its own waveform moving. Resuming adds to
  the same recording.
- **Discard** asks nothing and removes the recording, with `REJECT`. **Send** sends it, with `CONFIRM`.
- **TalkBack:** with TalkBack on, a double tap on the mic starts a locked recording directly, with the panel.
- **Reply:** in reply mode, the reply card stays above the recording, and the voice note replies to that message.
  Sending clears reply mode; discarding keeps it.
- **Text in the field:** the mic shows only when the field is empty, so recording never meets typed text. In edit mode
  there is no mic (spec 018).
- **Length:** at 15 minutes the recording stops by itself and stays in the panel, paused, to send or discard (owner,
  2026-12-22, spec question 4).
- **Interruptions:** a phone call, another app taking the microphone, or ZapFast going to the background while
  recording pauses the recording and locks it in the panel; nothing is sent by itself.
- **Back or leaving the chat** with a recording in the panel asks **"Discard voice message?"** with **Discard** and
  **Keep recording** (owner, 2026-12-22, spec question 5).
- **Microphone permission:** the first hold asks for the microphone permission; that hold records nothing. Once
  granted, the next hold records. If the owner refuses, a snackbar reads **"Allow the microphone to record voice
  messages"**; refused for good, the snackbar adds **"Settings"**, which opens ZapFast's page in the phone's settings.
- **A full phone** while recording stops the recording, keeps what was recorded in the panel and shows "Phone storage
  is full".

### Sending a voice note

- **On send** (release or the panel's send), the voice note shows at once as an upload bubble at the bottom: the
  voice note bubble with the recorded waveform and length, playable from the recording, and the clock in the meta
  line. The core works out the waveform it sends from the recording. When the core makes it a message, the bubble
  becomes that own message in place, with its receipts; the chat list shows "Voice message (0:12)".
- **One at a time, in order:** voice notes join item 13's uploads and follow its order rule: each waits for the one
  before it, photo, video, document or voice note, to be sent, cancelled or failed, and shows "Waiting" meanwhile.
- **Not connected:** the bubble reads "Waiting" and the voice note goes once connected, in order, without a tap.
- **Failed:** the bubble keeps its waveform, shows "Retry" on its button and "Not sent" in the meta line; a tap on
  Retry sends it again as a new voice note, replying to the same message if it is still there. The message menu on
  it offers **Retry** and **Delete**. This needs ZapFast to know which voice note failed (owner, 2026-12-22, spec
  question 6); if it cannot, the bubble goes away and a general "Couldn't send the voice message" notice shows.
- **When ZapFast stops** (swiped away from recents, killed, the phone restarted) before a voice note is sent, or while
  one is being recorded, it is kept. At the next start it is back in its chat as a failed voice note, "Not sent" with
  Retry and Delete; it is never sent by itself (owner, 2026-12-22, spec question 8). A recording still being made
  keeps what was recorded until ZapFast stopped.

### Other apps' sound (F-VOI-7)

- Playing or recording pauses music and video in other apps for as long as it lasts, in the background too.
- A phone call, or another app taking the sound, pauses the voice note or audio file; it does not resume by itself.
  Unplugging headphones or a Bluetooth headset going away pauses it too. These are spec 019's sound rules for the
  inline video.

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

- **One sound at a time** in ZapFast, from any bubble, the player card, the notification or the recording preview:
  starting a voice note stops any other voice note, audio file or inline video, starting a video stops the voice
  note, and holding the mic stops any playback first.
- **Very short and very long notes:** a 1-second note shows "0:01"; long notes keep the bubble's width, only the time
  grows.
- **Silence:** a silent recording sends; its waveform is flat.
- **Group chats:** incoming voice notes show the sender's name above the bubble as other messages (spec 016).
- **The self chat ("You"):** voice notes are own messages there; they never count as unplayed and send no receipt.
- **A note deleted for everyone** while playing stops, and the bubble becomes the deleted bubble (spec 016); a run
  goes on to the next note.
- **A chat that stops being writable** while recording: the recording is discarded and the composer is replaced as
  spec 018 says.
- **Unlinking** (item 6) stops playback, discards any recording and unsent voice notes, and deletes their files.
- **Rotation** keeps the playing note, its point, the recording and the panel.
- **Dark and light, right to left, large text, reduced motion, TalkBack:** every control has a spoken label ("Play
  voice message, 42 seconds", "Speed, 1.5 times", "Record voice message", "Discard recording", "Send voice message");
  under reduced motion the dot does not pulse and the button does not morph; the live waveform still follows the
  voice.
- **Recordings** live only in ZapFast's private storage. Each is deleted once sent, discarded, or failed and deleted.
  At each start, a recording that belongs to no unsent voice note is deleted.
- **Logs** never hold audio, file names, paths, chat names or waveforms (F-SEC-8).

## Alternatives considered

- **Pausing when ZapFast goes to the background:** simpler, with no media service or notification, but a note
  stops whenever the owner switches apps. The owner chose to keep playing with a notification (spec question 2).
- **Pausing when the phone leaves the ear,** as WhatsApp does: the sound never jumps to the loudspeaker, but the
  owner has to tap play again. The owner chose the speaker (spec question 3).
- **Ending a run once the chat is left:** no downloads or receipts without the chat on screen, but a long run of
  notes stops part-way. The owner chose to let it go on (spec question 9).
- **Losing unsent voice notes when ZapFast stops,** as item 13 does for media uploads: no files kept across
  restarts, but a recording is lost without a word, against the intent and NFR-7. The owner chose to keep them
  (spec question 8).
- **Keeping an unsent recording as a draft** when leaving the chat: the core keeps text drafts only; this change
  asks before discarding (spec question 5).
- **Sending a recording at the 15-minute cap by itself:** a note sent without the owner's tap reaches real people;
  it stops and waits instead (spec question 4).
- **The waveform at 48 bars** (TRD §8.6) instead of DESIGN's 28: DESIGN decides the looks (DESIGN §1.2), so 28.
- **Working out the waveform of notes sent without one,** by decoding the file on first play (TRD §7.5): correct
  bars for the few notes sent without one, at the cost of decoding each on first play. WhatsApp's apps send one, so
  even bars instead.
- **Encoding Opus on the phone, or handing the core the recording in pieces,** to hold less memory: more work and a
  risk to AC-23 for a limit the 15-minute cap already bounds.

## Risks and limits

- **Sending reaches real people.** Hands-on recordings go only to "You" and the contact chat the owner named (intent
  question 6); tests use the fake core and made-up sound.
- **Memory:** ZapFast writes the recording to a file and the bridge reads it (TRD T-10), so the samples do not
  cross the bridge, but the core encodes a recording whole: a 15-minute note holds about 170 MB while it is encoded.
  The 15-minute cap bounds it; AC-24 checks it on both phones. Accepted.
- **Playing in the background** keeps a media service running while a note plays or waits paused; Android may
  limit it on some phones (battery savers on the OnePlus and the Moto). Checked by hand on both (AC-9).
- **Switching to the speaker** when the phone leaves the ear plays the rest aloud; that is the owner's choice
  (spec question 3). Accepted.
- **A run in the background** downloads and marks notes played that the owner may not hear in full; it ends on
  roaming or Data Saver. Accepted (spec question 9).
- **The lock screen** shows the chat's name and picture while a note plays; the owner chose it (spec question 11).
- **The proximity sensor** differs between phones; the OnePlus and the Moto are checked by hand (AC-7).
- **Privacy:** the microphone is used only while the owner holds the mic or the panel is recording; Android shows its
  own microphone dot meanwhile.

## Acceptance criteria

| ID | When | Then | Checked by |
|---|---|---|---|
| AC-1 | A chat with incoming and own voice notes and an audio file, in light and dark | The bubbles look as DESIGN Conv's voice note and "Audio files" say: button, 28 bars, time, meta line, speed chip; the audio row without waveform or chip | Screenshot tests |
| AC-2 | A voice note is played, paused, seeked by drag and by tap, and played to its end; a playing note is deleted for everyone | The button morphs; time and played bars follow; playback starts from the dropped point; the deleted note stops and becomes the deleted bubble | UI tests on the fake core; hands-on |
| AC-3 | The speed chip is tapped once, the chat is left and ZapFast restarted; then tapped twice more | 1.5× after the restart; another chat stays 1×; then 2×, then 1× | Unit test; UI test; hands-on |
| AC-4 | An incoming voice note plays for the first time, then again; an own note; one played on the primary phone; ZapFast restarted | `MarkPlayed` is sent once, for the first only, asking for the receipt; the unplayed dot goes and stays gone after the restart | View model tests on the fake core; hands-on |
| AC-5 | Three incoming unplayed voice notes, one played, then a text, then another voice note; the same in a group with two senders | The run plays the unplayed ones in order, passes the played one, stops at the text; in the group it crosses senders | View model tests |
| AC-6 | A voice note and an audio file not downloaded, on Wi-Fi and mobile data; a tap on each | Voice notes download by themselves on both; audio files only on Wi-Fi; a tap downloads and plays; cancel and Retry work | Repository and view model tests; hands-on |
| AC-7 | A voice note plays from the speaker and the phone goes to the ear and away; with headphones | Earpiece and screen off when near; screen on and back to the speaker, still playing, when away; with headphones nothing changes | Hands-on on the OnePlus and the Moto |
| AC-8 | A voice note and an audio file play and the owner goes back to Chats, pauses, opens the card, closes it; opens another chat | The card shows with name and times for each; pause, tap and close work; another chat stops it | UI tests; screenshot test of the card |
| AC-9 | ZapFast goes to the background while a note plays, during a run with notes not downloaded, with the screen locked; headset buttons; swipe from recents | It keeps playing and the run goes on, downloading the next notes, the chat not marked read; the notification shows with the chat's name and picture, play, pause and close, on the lock screen too; its tap opens the chat; close stops it; headset buttons play and pause; the swipe stops it | Service, notification and view model tests; hands-on on the OnePlus and the Moto |
| AC-10 | Hold the mic and release after 3 s; after 0.5 s | A 3-second voice note is sent; the short one is not, and the tip shows | UI tests on the fake core; hands-on in "You" |
| AC-11 | Hold, slide left; hold, slide up | Cancel discards with `REJECT`; lock shows the panel with `SEGMENT_TICK`; the start played `CONFIRM` | UI tests; haptics by hand on the phone |
| AC-12 | In the panel: pause, preview, resume, discard; and pause, send | Preview plays what was recorded; resume adds to it; discard removes it; send sends the whole recording | UI tests; hands-on |
| AC-13 | Recording reaches 15 minutes | It stops and stays in the panel, paused | Unit test of the recorder with a fake clock |
| AC-14 | A call comes in, another app takes the microphone, or ZapFast goes to the background, while holding the mic | The recording pauses, locked in the panel; nothing is sent | UI test; hands-on |
| AC-15 | Back with a recording in the panel | "Discard voice message?" with Discard and Keep recording | UI test |
| AC-16 | The first hold with no permission; refused; refused for good | The permission is asked and nothing records; the snackbar; the snackbar with Settings | UI tests with a permission fake; hands-on |
| AC-17 | A voice note is sent while connected, while not connected, after a photo still uploading, and fails | Upload bubble then the own message; "Waiting" then sent once connected; "Waiting" until the photo is done; "Retry" and "Not sent", and Retry sends a new note | View model and repository tests on the fake core; screenshot tests of each state |
| AC-18 | A voice note in reply mode | It replies to the message; reply mode clears on send, stays on discard | View model test; hands-on in "You" |
| AC-19 | Music plays in another app, then a voice note plays; a call arrives during a note; headphones are unplugged | The music pauses; the note pauses and does not resume | Unit tests of the player rules; hands-on |
| AC-20 | ZapFast is killed with a voice note waiting to send, and while recording; then started | Both are back in the chat as "Not sent" with Retry and Delete, the recording with what was recorded; nothing is sent by itself | Repository tests on the fake core; hands-on in "You" |
| AC-21 | Sent, discarded, failed and deleted, unlinked, and at the next start | No recording is left in ZapFast's storage but those of unsent voice notes | Unit test of the clean-up |
| AC-22 | TalkBack, reduced motion, right to left, large text, rotation | Spoken labels as listed; double tap on the mic starts a locked recording; no pulse or morph under reduced motion; layouts hold; rotation keeps playback and recording | Screenshot tests (RTL, large text); UI tests; hands-on with TalkBack |
| AC-23 | Logs during recording, sending and playing | No audio, file name, path, chat name or waveform | Unit tests of `toString`s; logcat on the phone |
| AC-24 | A 15-minute voice note is recorded and sent in "You" on the OnePlus and the Moto, and received on the primary phone | It sends without ZapFast stopping; it is a WhatsApp voice note with its waveform and length, and plays | Hands-on |

## Concerns

- **Departures from the intent and the TRD:**
  - The intent said the core does not track played state (intent question 2). It does: `MarkPlayed` stores it
    across restarts, so the unplayed dot survives a restart with no extra work, and the owner's answer ("not
    needed") asks for nothing more.
  - TRD §7.5 works out the waveform of notes sent without one on first play; this spec draws even bars instead (see
    Alternatives).
  - The intent expected no fork change; Retry on a failed voice note may need one (below).
  - TRD §8.6 says 48 bars, DESIGN §8 says 28. DESIGN decides the looks (DESIGN §1.2); TRD §8.6 should read 28.
  - Playing in the background needs a media playback service (Android's `mediaPlayback` foreground service and a
    media session). TRD §7.1's manifest lists only the connection and call services; the plan adds this one.
  - Unsent voice notes are kept across a stop (spec question 8), as the intent and TRD §7.5 say, unlike item 13's
    media uploads, which are lost.
  - The TRD edits are the owner's (SDLC-GUIDE 7.18), or a line in this change's pull request if the owner agrees.
- **A failed voice send** reaches the app only as a general error (the core's `Sent` with an empty id), and a send
  refused while not connected as a refusal the bridge does not pass on yet. The plan first checks whether sending one
  at a time and the bridge's refusals already show which voice note failed; only if not, it makes the fork change,
  joined to item 13's while that one is still open ([spec 028](../028-media-send/spec.md#questions-for-the-owner),
  question 4).
- **No DESIGN mock for holding the mic before locking, the audio file bubble, the upload states of a voice note, the
  player card inside a conversation or the notification.** This spec describes them from DESIGN's parts (§8) and the
  Conv and VoiceRec mocks; their screenshots are shown to the owner as the DESIGN §13 check.
- **Build order:** documents only now; the build waits for steps 2b and 3a and for item 13 (owner, 2026-12-22); the
  player card waits for step 3b.

## Questions for the owner

1. **Automatic downloads.** Voice notes download by themselves on Wi-Fi and on mobile data, as photos do; audio
   files only on Wi-Fi, as videos and documents do. Right? Recommendation: yes; voice notes are small and are
   usually played at once.
   **Answer (owner, 2026-12-22):** yes: voice notes on Wi-Fi and mobile data, audio files only on Wi-Fi.
2. **ZapFast in the background.** Pause the voice note when ZapFast goes to the background, or keep playing with a
   media notification to control it? Recommendation: pause for now; playing on in the background needs a media
   notification and service, which can be later work.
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
   failed. Add voice notes to item 13's fork change, or leave it: a failed voice note's bubble goes away and a general
   "Couldn't send the voice message" notice shows, with no Retry. Recommendation: the fork change, joined to item
   13's if it is still open.
   **Answer (owner, 2026-12-22):** yes, the fork change, joined to item 13's if it is still open.
7. **EGM review of this spec.** Run it in this cloud session before you accept the spec, or skip it?
   Recommendation: run it.
   **Answer (owner, 2026-12-22):** run it before the spec is accepted.
8. **Unsent voice notes when ZapFast stops** (from the EGM review). Bring a voice note not yet sent, or one being
   recorded, back at the next start as "Not sent" with Retry and Delete, never sent by itself, or lose it?
   Recommendation: bring it back; the intent and TRD say a recording survives a kill.
   **Answer (owner, 2026-12-22):** bring it back.
9. **A run after leaving** (from the EGM review). Let the run go on after leaving the chat or ZapFast, downloading
   each next note as if tapped (not on roaming or Data Saver), without marking the chat read, or end it with the
   playing note? Recommendation: let it go on, since playback goes on in the background.
   **Answer (owner, 2026-12-22):** let it go on.
10. **If step 3b is late** (from the EGM review). Move playing in the background and its notification to the
    follow-up together with the player card? Recommendation: yes, so nothing ships half done.
    **Answer (owner, 2026-12-22):** yes.
11. **The lock screen** (from the EGM review). Show the chat's name and picture in the playing notification there,
    with later privacy features able to hide them? Recommendation: yes.
    **Answer (owner, 2026-12-22):** yes.

## Revisions

- 2026-12-22: item 11's spec ([change 022](../022-message-actions/spec.md)) replaces the long-press message menu with a selection. A failed voice note keeps Retry on its own button, and its Delete comes from the selection bar (Delete for me only). Accepted by the owner in that spec's question 6.
