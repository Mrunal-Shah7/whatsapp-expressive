# Build note: voice notes (TR-056)

Built in parts: the bridge (this section), the engine, then the screens (plan part 2).

## The bridge: branch `feature/voice-bridge`, from `main`. Built 2026-12-26.

### Problem

[Spec 029](spec.md): voice notes can be neither played nor recorded. This part lets the app and the core talk about them.

### Cause

The core could send a voice note but did not say which one failed, and the bridge passed on neither a recording, a received
note's waveform, whether it was played, nor the chat's playback speed.

### Change

- **Core** (fork PR 11, merged as `963d0b8`): a voice note sent with the app's id reports its end once, waits its turn in the chat,
  ends by itself when the connection stands still, and can be cancelled. The desktop app's own voice notes go as before.
- **`rust/zapfast-ffi`:** `send_voice_file` reads a recording (`voice_file.rs`) and hands it over; `MarkPlayed` and
  `SetChatVoiceSpeed`; voice notes and audio files are media of their own kinds, with waveform and played.
- **`core:model`, `core:bridge`:** the same as `sendVoice`, `markPlayed`, `setVoiceSpeed`, `VoiceFacts`, `VoiceSpeed`; `Waveform`
  works out bars as the core does; `initialsOf` moved here from the design system.
- **`core:data`:** voice notes download by themselves on metered networks too.
- **`feature:conversation`, `feature:mediaviewer`:** the bubbles look as before; the viewer leaves sounds out.
- **Docs:** reviews 04 and 10; two rules in `CLAUDE.md` from change 022 (owner, 2026-12-26).

### How it was checked

- **Commands:** the core: 1469 tests passed, clippy clean; the desktop's tests and builds on the fork's CI. The bridge: clippy clean,
  82 tests. Android: `spotlessCheck detekt lint test verifyRoborazziDebug :app:assembleDebug` clean, 1360 tests in 175 classes, 283
  images unchanged.
- **Hands-on:** (release build, OnePlus, the owner's account, 2026-12-26): ZapFast starts, and "You" opens and scrolls; no crash. Nothing was sent.
- **Run log:** none.

### Found while building

- The branch's review (1 important, 5 small, all fixed): message info in a group listed who played an own voice note under "Read by",
  as it knew only the old form of voice notes (`MessageInfoViewModelTest.onlyAVoiceOrVideoNoteIsPlayed`, now in the new form). The
  small ones are in the plan, "Decided while building".
- An older bridge test left out the new fields; completed.

### Not checked

- A real voice note's bubble, its reply card and its download on mobile data: "You" has none among its recent messages, a new one would
  have recorded the room, and opening another chat tells people it was read. Shown by tests and unchanged screenshots only.
- Sending a voice note to WhatsApp, a played receipt and the speed on another device: nothing in the app calls them yet. They are
  walked in "You" with the screens (AC-10, AC-4, AC-3).
- The bridge's memory on a 15-minute note (AC-24): with the screens, on the phone.

### Way back

Revert the merge. The core's archive has no new data; the submodule goes back with the revert.

## The engine: branch `feature/voice-engine`, from `feature/voice-bridge`. Built 2026-12-26.

### Problem

[Spec 029](spec.md): recording, playing, the run of unplayed notes, the notification, the earpiece, and recordings that are not lost.

### Cause

ZapFast had nothing that records, and only the players inside the conversation and the viewer.

### Change

- **`core:media`, package `voice`:** the recording file, the microphone, the phone's sound, the player with its service and notification,
  the earpiece.
- **`core:data`, package `voice`:** the recorder, unsent recordings, the player's rules and the run; `MediaRepository.fetch`; voice notes in
  `UploadQueue`.
- **Manifest:** the microphone, audio settings, wake lock and media playback permissions, and `VoicePlaybackService`.
- **Docs:** the TRD lines the owner agreed to (plan question 1), reviews 04 and 10.

### How it was checked

- **Commands:** `spotlessCheck detekt lint test verifyRoborazziDebug :app:assembleDebug` clean, 1428 tests in 185 classes, 283 images
  unchanged. Device tests (`phone-tests.ps1`) on the Moto Edge 40 Neo, Android 15: 39 passed. On the OnePlus the new `PlaybackTest`
  crashed on a fault of its own, since fixed; it has not run there again.
- **Hands-on:** none: no screen uses it.
- **Run log:** none.

### Found while building

- The branch's review: 9 important and 5 small findings, all fixed, with tests (plan, "Decided while building"). Most were hidden by a fake
  player that answered at once; it answers late now, as Android's does.
- A recording cut short by a stop came back but would have played as empty: its header still said there was nothing in it. Put right when it
  is restored (`VoiceDraftsTest.oneCutShortCanBePlayed`).
- On the Moto the script began while Android still had its mobile network, some 40 s after it was switched off, and two tests refused to start
  the core. It waits until there is no network at all now, and those tests say why they fail.
- `RealCoreBridgeTest` failed now and then: it read lists while another thread added to them. Fixed.

### Not checked

- The device tests on the OnePlus, on the final code.
- Real sound, in or out; the earpiece and the screen going dark; the notification; a headset; a call. All with the screens, on the
  OnePlus (AC-7, AC-9, AC-14, AC-19).
- Memory and storage on a 15-minute recording (AC-24).

### Way back

Revert the merge. `filesDir/voice/` then stays on the phone, unused, until ZapFast's data is cleared.
