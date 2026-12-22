# Intent: voice notes

**Status:** Accepted (owner, 2026-12-22)
**Triage:** [TR-056](../../triage.md) · **Raised by:** Owner · **Written:** 2026-12-22 by Claude, with the owner
**From:** [PRD §9.7](../../../PRD.md#97-voice-messages-voi) F-VOI-1 to F-VOI-7; [TRD §7.5](../../../TRD.md) and
TRD T-08, T-10; DESIGN §11 "VoiceRec" and "Conv" (the incoming voice note), the `VoiceNotePlayer` and
`FloatingOngoingCard` components, `screens/VoiceRec-*.png`, `screens/Conv-*.png`
**Build order:** 14

<!-- Status becomes: Accepted (owner, YYYY-MM-DD) | Rejected (owner, date): reason | Superseded by change NNN.
     Why and for whom. No solution design, no file names. -->

## Problem

Voice notes are one of the most used kinds of WhatsApp message, and ZapFast can neither play nor send them. Since
item 9 a received voice note is a placeholder bubble with its label and length ("Voice message (0:42)"); item 12
brought photos, videos and documents to life but left voice notes and audio files as they were (spec 019, intent
question 7). The composer's mic button is drawn but reads as unavailable. So listening to a voice note, or answering
one by voice, still means picking up the primary phone.

The core already does most of the work. It encodes 48 kHz mono audio as Opus and sends it as a voice note, with a
quote (`SendVoice`); it sends the played receipt (`MarkPlayed`); it stores a speed per chat (`SetChatVoiceSpeed`);
and each received voice note carries its length and the sender's 64-bar waveform. None of these cross the bridge
yet: the bridge passes a voice note only as a label, and its commands stop at text, edits, drafts, typing, downloads
and link previews. The core does not remember which voice notes were played on this device: its desktop app keeps
that only while it runs.

The PRD's words:

> **F-VOI-1** (P0): Hold the mic to record; slide left to cancel; slide up to lock hands-free. Show a live waveform and
> timer. Haptic on start, lock and cancel.
>
> **F-VOI-2** (P0): Locked recording offers pause, resume, preview playback and send.
>
> **F-VOI-3** (P0): Playback bubble: play/pause button (morphing shape), a waveform scrubber (core-provided waveform),
> elapsed/total time, and a speed toggle (1×, 1.5×, 2×) persisted per chat (core `SetChatVoiceSpeed`).
>
> **F-VOI-4** (P0): Consecutive unplayed voice notes autoplay in sequence. Mark them played (core `MarkPlayed`).
>
> **F-VOI-5** (P0): The proximity sensor switches to the earpiece and turns the screen off while the phone is at the
> ear.
>
> **F-VOI-6** (P1): Background playback continues when leaving the chat, with a dismissible mini player card above
> the floating nav bar (§10.1).
>
> **F-VOI-7** (P1): Pause other apps' media while recording or playing (audio focus).

## Proposed outcome

In any chat the owner can:

- play a received or sent voice note from its bubble, see it move along its waveform, drag to any point, and switch
  the speed between 1×, 1.5× and 2×, which the chat remembers;
- hear the next unplayed voice notes play on by themselves, and see which ones are still unplayed (unplayed means not
  played in ZapFast since it started and not reported played by the primary phone); the sender gets the played
  receipt as the account's receipt setting allows;
- hold the mic to record, slide left to cancel, slide up to lock; in a locked recording pause, resume, listen back,
  discard or send, also as a reply to a message;
- lift the phone to the ear to hear a voice note through the earpiece with the screen off;
- leave the chat while a voice note plays and keep listening, with a small player card to pause or close it;
- play an audio file someone sent (a song or a recording sent as a file) from its bubble.

Other apps' music pauses while ZapFast records or plays. The owner would notice it the first time a friend's voice
note plays in ZapFast and the owner answers it by voice, and the answer arrives on the primary phone as a normal
WhatsApp voice note with its waveform.

## Affected users and systems

- **Users:** the owner, on the OnePlus Nord CE 4 and the Moto, in any chat they read or write in.
- **Modules:** [03 Conversation](../../system-review/03-conversation-and-messaging.md) (the mic button, the recording
  panel that replaces the composer, reply while recording), [04 Media](../../system-review/04-media-voice-and-expressions.md)
  (recording, playback, the voice bubble, autoplay, the earpiece, the mini player), [02 Chat list](../../system-review/02-chat-list-and-organization.md)
  (the mini player card above the floating nav bar), [10 Platform](../../system-review/10-platform.md) (the bridge's
  voice commands and content, the design system's `VoiceNotePlayer`, `WaveformSeekBar` and `FloatingOngoingCard`).
- **Outside systems:** WhatsApp's servers (a sent voice note is heard by the chat's members; played receipts reach the
  sender); the phone's microphone, speaker, earpiece and proximity sensor; other apps' audio (audio focus).

## Constraints

- **Documents now, build later** (owner, 2026-12-22): the intent, spec and plan are written while the Material 3
  Expressive overhaul goes on. No build work starts until the overhaul steps item 14 builds on have merged: step 2b
  (colours, TR-051) and step 3a (conversation and composer, TR-052); for the mini player card, step 3b (chat list and
  shell, TR-053). Item 13 changes the same composer, so its build and item 14's run one after the other, never
  together.
- **Sending reaches real people.** Every hands-on recording is sent only in chats the owner names for that run,
  starting with the "You" chat (CLAUDE.md "Safety"); CI and screenshot tests use `FakeCoreBridge` and made-up audio
  only.
- **What must not change:** text sending, replies, edits, drafts and the outbox (spec 018); how photos, videos and
  documents look, download and play (spec 019), including the video player's own sound and audio focus; the layering
  rules (TRD §6.2).
- **A new permission.** Recording needs the microphone permission, asked the first time the owner holds the mic (TRD
  §7.1, "just in time"); it is the first runtime permission since notifications. Turning the screen off at the ear
  needs the proximity wake lock, which Android grants without asking.
- **Long recordings.** WhatsApp's cap is 15 minutes. A recording goes to a file as it is made, not into memory, and
  survives the app being killed until it is sent (TRD T-10).
- Bundle any fork change into one fork pull request and move the core once (CLAUDE.md "Resources and disk"). None is
  expected: `SendVoice`, `MarkPlayed` and `SetChatVoiceSpeed` exist, and recording and playback are the app's
  (TRD T-08, T-10). The core's own audio output (cpal) is not used.
- Recordings and received audio never go into logs, fixtures, screenshots or commits (PRD F-SEC-8).

## Open questions

For the owner, in one message.

1. **Audio files.** Item 12 left received audio files (a song or a recording sent as a file, not a voice note) as
   placeholders for this item. Play them here too, from a simpler bubble with no waveform? Recommendation: yes; it is
   the same player.
   **Answer (owner, 2026-12-22):** yes, play received audio files too.
2. **Played on this device.** The core does not remember which voice notes were played in ZapFast; a note played on
   the primary phone does come back as played. Should ZapFast remember what it played across restarts, so autoplay
   and the unplayed mark stay right? Recommendation: yes, ZapFast keeps its own small list.
   **Answer (owner, 2026-12-22):** not needed. ZapFast remembers what it played only while it runs; after a restart a
   note counts as unplayed unless the primary phone reported it played.
3. **The mini player and step 3b.** The card sits above the floating nav bar, which step 3b reworks. Keep background
   playback and the card in this item, built after step 3b merges, or build the rest first and add the card in a
   short follow-up? Recommendation: keep it in this item; if step 3b is still open when the rest is ready, the card
   moves to a follow-up rather than holding the item back.
   **Answer (owner, 2026-12-22):** yes, as recommended.
4. **Order with item 13.** Both items change the composer and the bridge's send commands. Build item 14 after item
   13 merges, as the build order has it? Recommendation: yes, item 13 first.
   **Answer (owner, 2026-12-22):** yes, item 13 first.
5. **The earpiece at the ear** (F-VOI-5). It needs a phone check of the sensor and the screen turning off. Keep it in
   this item? Recommendation: keep it; it is a P0 and small.
   **Answer (owner, 2026-12-22):** yes, keep it.
6. **Hands-on chats.** Which chats may the hands-on run send voice notes to, besides "You"? The same contact chat as
   item 13?
   **Answer (owner, 2026-12-22):** yes: "You" and the same contact chat as item 13 (not written here, CLAUDE.md
   "Test data").

## Revisions

- 2026-12-22: the owner's answers recorded under each question; the outcome says what "unplayed" means without a
  stored list (question 2).
- 2026-12-22: accepted by the owner.
